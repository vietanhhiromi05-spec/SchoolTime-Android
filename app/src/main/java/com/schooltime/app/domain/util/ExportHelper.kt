package com.schooltime.app.domain.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.schooltime.app.domain.model.LessonWithSubject
import com.schooltime.app.domain.model.UserSettings
import java.io.File
import java.io.FileOutputStream

object ExportHelper {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun exportTimetableToPdf(
        context: Context,
        scheduleName: String,
        settings: UserSettings,
        lessons: List<LessonWithSubject>
    ): File {
        val pageWidth = 1120
        val pageHeight = 790
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        drawTimetableCanvas(canvas, pageWidth, pageHeight, scheduleName, settings, lessons)
        pdfDocument.finishPage(page)

        val outFile = File(exportsDir(context), "SchoolTime_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return outFile
    }

    fun exportTimetableToImage(
        context: Context,
        scheduleName: String,
        settings: UserSettings,
        lessons: List<LessonWithSubject>
    ): File {
        val width = 1400
        val height = 980
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawTimetableCanvas(canvas, width, height, scheduleName, settings, lessons)

        val outFile = File(exportsDir(context), "SchoolTime_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bitmap.recycle()
        return outFile
    }

    private fun drawTimetableCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        scheduleName: String,
        settings: UserSettings,
        lessons: List<LessonWithSubject>
    ) {
        canvas.drawColor(Color.parseColor("#F8FAFC"))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 15f
        }
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4F46E5")
        }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val gridLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1.5f
            style = Paint.Style.STROKE
        }
        val cellBg = Paint(Paint.ANTI_ALIAS_FLAG)
        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellSubText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 11f
        }

        canvas.drawText("SchoolTime – $scheduleName", 40f, 48f, titlePaint)
        canvas.drawText(
            "${settings.studentName}  •  Lớp ${settings.className}  •  ${settings.schoolName}",
            40f,
            74f,
            subtitlePaint
        )

        val days = if (settings.showSunday) (1..7).toList() else (1..6).toList()
        val leftCol = 90f
        val topMargin = 100f
        val tableWidth = width - 80f
        val dayColWidth = (tableWidth - leftCol) / days.size
        val headerHeight = 42f
        val rowCount = 12
        val rowHeight = (height - topMargin - headerHeight - 40f) / rowCount

        // Draw header row
        canvas.drawRoundRect(
            RectF(40f, topMargin, 40f + tableWidth, topMargin + headerHeight),
            12f, 12f, headerBg
        )
        canvas.drawText("Tiết", 40f + leftCol / 2f, topMargin + 26f, headerText)
        days.forEachIndexed { idx, day ->
            val x = 40f + leftCol + idx * dayColWidth
            canvas.drawText(ScheduleLogic.dayName(day), x + dayColWidth / 2f, topMargin + 26f, headerText)
        }

        for (r in 0 until rowCount) {
            val y = topMargin + headerHeight + r * rowHeight
            val periodNum = r + 1
            val sessionLabel = when (periodNum) {
                in 1..3 -> "Sáng T$periodNum"
                in 4..6 -> "Chiều T$periodNum"
                else -> "Tối T$periodNum"
            }

            canvas.drawRect(40f, y, 40f + leftCol, y + rowHeight, gridLine)
            canvas.drawText(sessionLabel, 48f, y + rowHeight / 2f + 4f, cellText)

            days.forEachIndexed { dIdx, day ->
                val x = 40f + leftCol + dIdx * dayColWidth
                val rect = RectF(x, y, x + dayColWidth, y + rowHeight)
                val match = lessons.firstOrNull {
                    it.lesson.dayOfWeek == day && it.lesson.periodNumber == periodNum
                }
                if (match != null) {
                    val baseColor = match.subject.colorHex.toInt()
                    cellBg.color = Color.argb(
                        38,
                        Color.red(baseColor),
                        Color.green(baseColor),
                        Color.blue(baseColor)
                    )
                    canvas.drawRoundRect(RectF(x + 3, y + 3, x + dayColWidth - 3, y + rowHeight - 3), 8f, 8f, cellBg)
                    canvas.drawText(
                        match.subject.name.take(18),
                        x + 10f,
                        y + 22f,
                        cellText
                    )
                    canvas.drawText(
                        "${match.lesson.room} • ${match.lesson.startTime}",
                        x + 10f,
                        y + 40f,
                        cellSubText
                    )
                }
                canvas.drawRect(rect, gridLine)
            }
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareScheduleAsText(
        context: Context,
        scheduleName: String,
        settings: UserSettings,
        lessons: List<LessonWithSubject>
    ) {
        val sb = StringBuilder()
        sb.appendLine("THỜI KHÓA BIỂU: $scheduleName")
        sb.appendLine("Học sinh: ${settings.studentName} - Lớp ${settings.className}")
        sb.appendLine("Trường: ${settings.schoolName}")
        sb.appendLine()
        val days = lessons.groupBy { it.lesson.dayOfWeek }.toSortedMap()
        days.forEach { (day, dayLessons) ->
            sb.appendLine(ScheduleLogic.dayName(day))
            dayLessons.sortedWith(compareBy({ it.lesson.session }, { it.lesson.periodNumber }))
                .forEach { item ->
                    sb.appendLine(
                        "  • ${item.lesson.session.label} - Tiết ${item.lesson.periodNumber} " +
                            "(${item.lesson.startTime}-${item.lesson.endTime}): ${item.subject.name} " +
                            "[${item.lesson.room}] - ${item.lesson.teacher}"
                    )
                }
            sb.appendLine()
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ thời khóa biểu"))
    }
}
