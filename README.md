# SchoolTime – Thời Khóa Biểu (Android Studio Project)

Ứng dụng Android quản lý và theo dõi thời khóa biểu học tập, xây dựng theo kiến trúc **MVVM**, **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room Database**, **DataStore Preferences**, **WorkManager** và **Navigation Compose**.

## Yêu cầu hệ thống
- Android Studio Ladybug (2024.2+) hoặc mới hơn
- JDK 17
- Android SDK API 36 (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26` — Android 8.0 trở lên)

## Tính năng chính đã triển khai
- **Splash Screen**: Hiệu ứng animation logo & chuyển cảnh mượt.
- **Dashboard (Trang chủ)**: Lời chào theo giờ, ngày tháng/thứ, thông tin học sinh/lớp/trường, thống kê số tiết & tiến độ học trong ngày, **thẻ Tiết học tiếp theo / Đang diễn ra** có **đếm ngược trực tiếp mỗi giây**, danh sách Timeline với badge `Đã học / Đang học / Sắp học`.
- **Thời khóa biểu tuần**: Chuyển ngày Thứ 2 – Thứ 7 (tùy chọn bật Chủ Nhật), nút **Hôm nay**, tách rõ **Buổi sáng / Buổi chiều**, tìm kiếm theo môn/GV/phòng, lọc theo buổi.
- **Chi tiết tiết học**: Xem đầy đủ thông tin, ghi chú, dụng cụ cần mang, lịch kiểm tra, chỉnh sửa (có kiểm tra trùng lịch) và xóa có xác nhận.
- **Quản lý lịch học**:
  - Quản lý **nhiều thời khóa biểu** (tạo mới, chuyển đổi, xóa).
  - CRUD **môn học** với bảng màu phân biệt & ghi chú dụng cụ học tập.
  - CRUD **tiết học** có **kiểm tra trùng lịch** và hỗ trợ **tuần học luân phiên (Tuần lẻ A / Tuần chẵn B)**.
- **Thông báo & Nhắc lịch**: WorkManager chạy nền định kỳ 15 phút kiểm tra tiết sắp bắt đầu/kiểm tra, tùy chỉnh thời gian nhắc `5 / 10 / 15 / 30 phút`, nút gửi thông báo thử nghiệm.
- **Cài đặt & Dữ liệu**:
  - Lưu hồ sơ học sinh, chế độ Sáng/Tối/Theo hệ thống, khung giờ sáng/chiều bằng **DataStore**.
  - **Xuất thời khóa biểu** ra **PDF**, **ảnh PNG** và chia sẻ dạng văn bản.
  - **Sao lưu và khôi phục dữ liệu bằng tệp JSON** thực tế (Room transaction).
  - **Kiến trúc đồng bộ API nhà trường** (`SchoolSyncDataSource`) tách riêng, hiển thị trung thực trạng thái ngoại tuyến khi chưa cấu hình máy chủ.

## Hướng dẫn mở & Build APK
1. Giải nén `SchoolTime_Android_Project.zip`.
2. Mở Android Studio → **Open** → chọn thư mục `SchoolTime`.
3. Chờ Gradle Sync tải dependencies.
4. Để chạy kiểm thử logic:
   - Mở Terminal trong Android Studio và chạy `./gradlew test` (hoặc chạy class `ScheduleLogicTest`).
5. Để build **Debug APK**:
   - Trên menu Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
   - Hoặc qua Terminal: `./gradlew assembleDebug`
   - File APK xuất ra tại: `app/build/outputs/apk/debug/app-debug.apk`.
6. Chuyển file `app-debug.apk` sang điện thoại Android (8.0+) và cài đặt.

> **Lưu ý về dữ liệu mẫu**: Khi mở ứng dụng lần đầu, Room Database tự động nạp sẵn thời khóa biểu mẫu (Thứ 2 – Thứ 7 và một số tiết buổi chiều) để bạn kiểm tra ngay. Bạn có thể chỉnh sửa hoặc xóa toàn bộ.


## Ghi chú Gradle Wrapper
Chạy lệnh `gradle wrapper` một lần trong Terminal của Android Studio để tự sinh `gradlew`, `gradlew.bat` và `gradle/wrapper/gradle-wrapper.jar` nếu chưa có sẵn.
