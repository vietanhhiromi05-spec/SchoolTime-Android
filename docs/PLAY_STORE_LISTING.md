# Hồ Sơ Phát Hành Google Play – SchoolTime (Thời khóa biểu TNUT)

## 1. Thông tin gian hàng (Store Listing)
- **Tên ứng dụng:** `SchoolTime – Thời khóa biểu TNUT`
- **Mô tả ngắn (< 80 ký tự):** `Xem lịch học TNUT, đếm ngược tiết tiếp theo và nhắc học lúc 20:36 mỗi ngày.` *(75 ký tự)*
- **Mô tả đầy đủ:**
  > SchoolTime là ứng dụng độc lập miễn phí 100%, không quảng cáo, giúp sinh viên Trường Đại học Kỹ thuật Công nghiệp – Đại học Thái Nguyên (TNUT) theo dõi và quản lý thời khóa biểu gọn gàng trên Android.
  >
  > **Tính năng nổi bật:**
  > - Dashboard trực quan với thẻ đếm ngược trực tiếp đến tiết học tiếp theo và Timeline trạng thái *Đã học / Đang học / Sắp học*.
  > - Đồng bộ thời khóa biểu trực tiếp từ tài khoản sinh viên cổng `portal.tnut.edu.vn` qua HTTPS (mật khẩu không lưu trên thiết bị).
  > - Tự động nhắc lịch học ngày mai lúc **20:36 hằng đêm** — nếu ngày mai không có tiết học sẽ thông báo *Bạn rảnh!*.
  > - Hỗ trợ dùng ngoại tuyến và nhập lịch thủ công không cần đăng nhập.
  > - Quản lý nhiều thời khóa biểu, môn học, phát hiện trùng lịch, tuần chẵn/lẻ.
  > - Xuất PDF, ảnh PNG, chia sẻ văn bản và sao lưu/khôi phục JSON (không chứa mật khẩu/token).
  >
  > *Lưu ý: SchoolTime là ứng dụng độc lập do bên thứ ba phát triển, không phải ứng dụng chính thức của Trường Đại học Kỹ thuật Công nghiệp Thái Nguyên (TNUT).*

## 2. Release Notes (v1.0.0)
- Phiên bản đầu tiên phát hành trên Google Play: giao diện Material Design 3 (Sáng/Tối), đồng bộ TNUT qua HTTPS, nhắc lịch hằng đêm lúc 20:36 (tự báo rảnh), xuất PDF/PNG và sao lưu JSON.

## 3. Hướng dẫn ký ứng dụng (Google Play App Signing)
1. Tự tạo upload keystore trên máy cá nhân (KHÔNG commit lên Git):
   ```bash
   keytool -genkey -v -keystore schooltime-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias schooltime
   ```
2. Tạo file `keystore.properties` ở thư mục gốc dự án (đã bị `.gitignore` loại trừ):
   ```properties
   storeFile=schooltime-upload.jks
   storePassword=MAT_KHAU_KEYSTORE_CUA_BAN
   keyAlias=schooltime
   keyPassword=MAT_KHAU_KEY_CUA_BAN
   ```
3. Sao lưu `.jks` và mật khẩu ở nơi an toàn.

## 4. Lệnh kiểm thử & Build AAB / APK Release
Chạy trong Terminal của **Android Studio** (JDK 17 + Android SDK API 36):
```bash
./gradlew test
./gradlew bundleRelease      # -> app/build/outputs/bundle/release/app-release.aab
./gradlew assembleRelease    # -> app/build/outputs/apk/release/app-release.apk
```

## 5. Quy trình 13 bước phát hành cho tài khoản Google Play Console mới
1. Đăng ký tài khoản **Google Play Developer** (phí đăng ký một lần của Google).
2. Hoàn tất **xác minh danh tính** (CCCD/hộ chiếu và thông tin liên hệ).
3. Vào Play Console → **Create app** → đặt tên `SchoolTime – Thời khóa biểu TNUT`, loại `App`, `Free`.
4. Khai báo **Store Listing** (Icon `512×512`, Feature Graphic `1024×500`, mô tả ngắn/đầy đủ, tối thiểu 2 ảnh chụp màn hình điện thoại từ máy thật/Emulator).
5. Hoàn tất **App Content**: đăng `docs/privacy_policy.html` lên URL HTTPS công khai, khai báo **Data Safety** (theo `DATA_SAFETY_GUIDE.md`), **Content Rating**, **Target Audience**, **Ads = Không có quảng cáo**.
6. Tải file `app-release.aab` lên nhánh **Internal Testing** để tự kiểm tra trên thiết bị thật.
7. Chuyển bản build đạt yêu cầu sang **Closed Testing**.
8. Mời tối thiểu **12 người thử nghiệm** cài và sử dụng liên tục trong **14 ngày** (nếu tài khoản cá nhân mới thuộc diện bắt buộc của Google Play).
9. Thu thập phản hồi về đăng nhập sai mật khẩu, mất mạng, đồng bộ lặp lại, thông báo 20:36, từ chối quyền thông báo và khởi động lại thiết bị.
10. Sửa toàn bộ lỗi phát sinh (tăng `versionCode` nếu tải lại AAB mới).
11. Nộp đơn **Apply for Production** sau khi đủ điều kiện Closed Testing.
12. Gửi bản phát hành lên **Production** để Google xét duyệt.
13. Theo dõi **Android Vitals** (crash/ANR rate) sau khi ứng dụng được công khai.
