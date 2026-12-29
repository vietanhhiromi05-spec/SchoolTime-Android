package com.schooltime.app.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.schooltime.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val changelog: String,
    val downloadUrl: String,
    val forceUpdate: Boolean = false
)

sealed class ApkInstallResult {
    data object InstallerLaunched : ApkInstallResult()
    data object NeedsInstallPermission : ApkInstallResult()
    data class Error(val message: String) : ApkInstallResult()
}

/**
 * Kiểm tra cập nhật và tải/cài đặt trực tiếp APK từ GitHub Releases (HTTPS).
 */
object AppUpdateChecker {
    const val UPDATE_JSON_URL: String =
        "https://raw.githubusercontent.com/vietanhhiromi05-spec/SchoolTime-Updates/main/update.json"

    private const val PREFS_NAME = "schooltime_update_prefs"
    private const val KEY_SKIPPED_VERSION_CODE = "skipped_version_code"
    private const val MAX_JSON_BYTES = 128 * 1024
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L
    private const val MAX_REDIRECTS = 6
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(
        context: Context,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val urlStr = UPDATE_JSON_URL.trim()
        if (urlStr.isBlank() || !urlStr.startsWith("https://")) return@withContext null

        val skippedVersion = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SKIPPED_VERSION_CODE, 0)

        var conn: HttpURLConnection? = null
        try {
            val sep = if (urlStr.contains("?")) "&" else "?"
            val freshUrl = "$urlStr${sep}t=${System.currentTimeMillis()}"
            conn = (URL(freshUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                defaultUseCaches = false
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = readBoundedText(conn.inputStream, MAX_JSON_BYTES) ?: return@withContext null
            parseUpdateInfo(body, currentVersionCode, skippedVersion)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Tải file APK trực tiếp vào cacheDir/updates/schooltime_update.apk (chỉ cho phép HTTPS),
     * theo dõi tiến độ 0f..1f (hoặc -1f nếu server không gửi Content-Length).
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(downloadUrl.startsWith("https://")) {
                "Liên kết tải phải sử dụng giao thức HTTPS an toàn."
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "schooltime_update.apk")
            if (outFile.exists()) outFile.delete()

            var currentUrl = downloadUrl
            var conn: HttpURLConnection? = null
            try {
                var redirects = 0
                while (true) {
                    val urlObj = URL(currentUrl)
                    require(urlObj.protocol.equals("https", ignoreCase = true)) {
                        "Chuyển hướng không an toàn (không phải HTTPS)."
                    }
                    conn = (urlObj.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        useCaches = false
                        defaultUseCaches = false
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        instanceFollowRedirects = false
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                    val code = conn.responseCode
                    if (code in 301..308) {
                        val location = conn.getHeaderField("Location")?.trim().orEmpty()
                        conn.disconnect()
                        require(location.isNotBlank() && redirects < MAX_REDIRECTS) {
                            "Không thể theo dõi liên kết tải APK (HTTP $code)."
                        }
                        currentUrl = URL(urlObj, location).toString()
                        redirects++
                        continue
                    }
                    require(code in 200..299) {
                        "Không tải được bản cập nhật (HTTP $code)."
                    }
                    break
                }

                val activeConn = conn ?: error("Không mở được kết nối tải xuống.")
                val totalBytes = activeConn.contentLengthLong
                if (totalBytes > MAX_APK_BYTES) {
                    error("Tệp APK vượt quá giới hạn an toàn 150 MB.")
                }

                var downloaded = 0L
                var lastEmitMs = 0L
                activeConn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                error("Tệp APK vượt quá giới hạn an toàn 150 MB.")
                            }
                            output.write(buffer, 0, read)
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 80L) {
                                lastEmitMs = now
                                val p = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else -1f
                                withContext(Dispatchers.Main) { onProgress(p) }
                            }
                        }
                    }
                }
                require(outFile.exists() && outFile.length() > 100_000L) {
                    "Tệp APK tải về bị lỗi hoặc không đầy đủ."
                }
                withContext(Dispatchers.Main) { onProgress(1f) }
                outFile
            } catch (e: Exception) {
                if (outFile.exists()) outFile.delete()
                throw e
            } finally {
                conn?.disconnect()
            }
        }
    }

    /**
     * Mở trình cài đặt APK của Android từ file đã tải về.
     * Trên Android 8.0+, nếu chưa cấp quyền "Cài đặt ứng dụng không rõ nguồn gốc"
     * thì mở thẳng trang cài đặt quyền của SchoolTime.
     */
    fun installApk(context: Context, apkFile: File): ApkInstallResult {
        if (!apkFile.exists()) {
            return ApkInstallResult.Error("Không tìm thấy tệp APK đã tải.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                return runCatching {
                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(settingsIntent)
                    ApkInstallResult.NeedsInstallPermission
                }.getOrElse {
                    ApkInstallResult.Error("Hãy bật quyền 'Cài đặt ứng dụng không rõ nguồn gốc' cho SchoolTime trong Cài đặt.")
                }
            }
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallResult.InstallerLaunched
        }.getOrElse {
            ApkInstallResult.Error("Không thể mở trình cài đặt APK: ${it.localizedMessage ?: "lỗi không rõ"}")
        }
    }

    internal fun parseUpdateInfo(
        rawJson: String,
        currentVersionCode: Int,
        skippedVersionCode: Int
    ): AppUpdateInfo? {
        val obj = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
        val latestCode = obj["latestVersionCode"]?.jsonPrimitive?.intOrNull
            ?: obj["latestVersionCode"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            ?: return null
        if (latestCode <= currentVersionCode) return null

        val latestName = obj["latestVersionName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "v$latestCode" }
        val changelog = obj["changelog"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "Phiên bản mới đã sẵn sàng với các cải tiến hiệu năng và sửa lỗi." }
        val downloadUrl = obj["downloadUrl"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (!downloadUrl.startsWith("https://")) return null

        val forceUpdate = obj["forceUpdate"]?.jsonPrimitive?.booleanOrNull ?: false
        if (!forceUpdate && latestCode <= skippedVersionCode) return null

        return AppUpdateInfo(
            latestVersionCode = latestCode,
            latestVersionName = latestName,
            changelog = changelog,
            downloadUrl = downloadUrl,
            forceUpdate = forceUpdate
        )
    }

    fun skipVersion(context: Context, versionCode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SKIPPED_VERSION_CODE, versionCode)
            .apply()
    }

    private fun readBoundedText(input: InputStream, maxBytes: Int): String? {
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val n = stream.read(buf)
                if (n == -1) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
