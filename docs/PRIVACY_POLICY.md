# Chính Sách Quyền Riêng Tư – SchoolTime (Thời Khóa Biểu)

**Cập nhật lần cuối:** 28/12/2026  
**Tên ứng dụng:** SchoolTime – Thời Khóa Biểu  
**Tuyên bố độc lập:** SchoolTime là ứng dụng độc lập hỗ trợ sinh viên quản lý thời khóa biểu cá nhân, **không phải** ứng dụng chính thức của Trường Đại học Kỹ thuật Công nghiệp Thái Nguyên (TNUT) và không có liên kết ủy quyền với nhà trường hoặc Google.

## 1. Dữ liệu ứng dụng xử lý
- **Hồ sơ học tập cục bộ:** Tên hiển thị, lớp học và tên trường (do người dùng tự nhập hoặc đọc từ thời khóa biểu sau khi đăng nhập).
- **Thông tin đăng nhập cổng TNUT:** Khi người dùng chủ động sử dụng tính năng đồng bộ, **mã sinh viên và mật khẩu** được gửi **trực tiếp qua HTTPS** từ thiết bị của người dùng tới máy chủ chính thức `https://portal.tnut.edu.vn/` để xác thực và tải dữ liệu thời khóa biểu.
  - SchoolTime **không** lưu trữ mật khẩu trên thiết bị.
  - SchoolTime **không** gửi tài khoản hoặc mật khẩu tới bất kỳ máy chủ bên thứ ba nào.
  - Access token được **mã hóa bằng Android Keystore (AES-256-GCM)** và lưu cục bộ trên thiết bị để hỗ trợ đồng bộ lại TKB, và bị xóa ngay khi người dùng nhấn **Đăng xuất** hoặc **Xóa toàn bộ dữ liệu**.
- **Dữ liệu thời khóa biểu:** Môn học, giảng viên, phòng học, khung giờ, ghi chú và lịch kiểm tra được lưu **cục bộ trên thiết bị** bằng Room Database và DataStore.
- **Cookie WebView dự phòng:** Nếu người dùng mở chế độ *Cổng Web TNUT (dự phòng)*, cookie phiên đăng nhập của `portal.tnut.edu.vn` được lưu cục bộ bởi Android `CookieManager` và bị xóa ngay khi người dùng nhấn **Đăng xuất** hoặc **Xóa toàn bộ dữ liệu trên máy**.
- **Tệp xuất & chia sẻ:** Khi người dùng chủ động chọn *Xuất PDF*, *Xuất ảnh PNG*, *Sao lưu JSON* hoặc *Chia sẻ văn bản*, tệp được tạo tạm trên thiết bị và chỉ chia sẻ tới ứng dụng đích mà người dùng chọn thông qua hộp thoại chia sẻ của Android.

## 2. Chia sẻ với bên thứ ba
SchoolTime **không** tích hợp SDK quảng cáo, **không** bán hoặc chia sẻ dữ liệu người dùng cho bên thứ ba.

## 3. Biện pháp bảo vệ dữ liệu
- Chỉ cho phép kết nối mã hóa **HTTPS** (`usesCleartextTraffic="false"` và `network_security_config.xml`).
- Vô hiệu hóa sao lưu đám mây tự động (`allowBackup="false"` và loại trừ database/file trong `data_extraction_rules.xml`).
- WebView dự phòng chặn tên miền giả mạo, chặn scheme nguy hiểm (`javascript:`, `file:`, `content:`, `intent:`), tắt cookie bên thứ ba và tắt truy cập tệp cục bộ.

## 4. Lưu trữ và quyền xóa dữ liệu của người dùng
- Dữ liệu thời khóa biểu được lưu cục bộ cho tới khi người dùng tự xóa hoặc gỡ cài đặt ứng dụng.
- Người dùng có thể xóa **toàn bộ dữ liệu cục bộ, cài đặt và cookie phiên đăng nhập** bất kỳ lúc nào tại **Cài đặt → Xóa toàn bộ dữ liệu trên máy & Đăng xuất**.
- Vì SchoolTime không sở hữu hệ thống tài khoản sinh viên của nhà trường, để đổi mật khẩu hoặc xóa tài khoản gốc, vui lòng liên hệ quản trị hệ thống tại `https://portal.tnut.edu.vn/`.

## 5. English Summary
SchoolTime is an independent timetable app for students (not affiliated with TNUT). All schedules, notes, and settings are stored locally on your device. When you choose to sync, your TNUT student ID and password are transmitted directly over HTTPS to `https://portal.tnut.edu.vn/` solely to fetch your timetable; your password is never stored and no data is shared with third parties. You can erase all local data and session cookies anytime via **Settings → Clear all local data & Logout**.

## 6. Bảng khai báo Google Play Data Safety (tham khảo)
| Loại dữ liệu | Thu thập gửi về máy chủ nhà phát triển? | Chia sẻ bên thứ ba? | Mục đích & xử lý |
|---|---|---|---|
| Tài khoản / mật khẩu TNUT | Không | Không | Gửi trực tiếp HTTPS tới `portal.tnut.edu.vn`; không lưu mật khẩu |
| Access token | Không | Không | Mã hóa AES-256-GCM trong Android Keystore, tự hủy sau 30 ngày hoặc khi đăng xuất |
| Lịch học, điểm, lịch thi, học phí | Không | Không | Lưu cục bộ bằng Room Database trên thiết bị |
| Nhật ký phân tích / quảng cáo | Không | Không | Không tích hợp SDK quảng cáo hay theo dõi |
