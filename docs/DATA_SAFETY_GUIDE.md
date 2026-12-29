# Hướng Dẫn Khai Báo Data Safety – Google Play Console

> **Nguyên tắc:** Khai báo chính xác 100% theo hành vi thực tế của mã nguồn SchoolTime hiện tại.

## Tổng quan
| Câu hỏi Play Console | Gợi ý trả lời | Căn cứ mã nguồn |
|---|---|---|
| Ứng dụng có thu thập/chia sẻ dữ liệu người dùng ra máy chủ nhà phát triển không? | **Không** (tất cả dữ liệu lưu cục bộ trên máy; yêu cầu đăng nhập chỉ gửi thẳng tới `portal.tnut.edu.vn` của trường) | Không có backend riêng, không có SDK analytics/ads |
| Dữ liệu có được mã hóa khi truyền tải (in transit) không? | **Có** | `usesCleartextTraffic="false"`, `network_security_config.xml` |
| Người dùng có thể yêu cầu xóa dữ liệu không? | **Có** (xóa trực tiếp ngay trong app) | `Cài đặt → Xóa toàn bộ dữ liệu trên máy & Đăng xuất` |
| Ứng dụng có tạo tài khoản riêng (SchoolTime Account) không? | **Không** | Chỉ xác thực tạm thời với tài khoản cổng `portal.tnut.edu.vn` |
| Có chia sẻ dữ liệu với bên thứ ba không? | **Không** | Không tích hợp SDK quảng cáo hay bên thứ ba |

## Phân loại dữ liệu để chủ dự án rà soát lại
- **Dữ liệu chỉ lưu cục bộ trên thiết bị:** Thời khóa biểu, môn học, ghi chú, cài đặt giao diện, tùy chọn nhắc lịch 20:36.
- **Dữ liệu gửi trực tiếp tới cổng trường khi đồng bộ:** Mã sinh viên + mật khẩu qua HTTPS (`portal.tnut.edu.vn`). Không lưu mật khẩu.
- **Tệp xuất do người dùng chủ động tạo:** PDF, PNG, JSON (qua Android Share Sheet / `FileProvider`).
- **Quyền Android đang dùng:**
  - `INTERNET`: đăng nhập & đồng bộ `portal.tnut.edu.vn`.
  - `POST_NOTIFICATIONS`: chỉ xin khi người dùng bật nhắc lịch hoặc chạy thử thông báo (Android 13+).
  - `RECEIVE_BOOT_COMPLETED`: WorkManager tự khôi phục lịch nhắc sau khi khởi động lại máy.
  - `VIBRATE`: rung nhẹ khi đến giờ nhắc học.
