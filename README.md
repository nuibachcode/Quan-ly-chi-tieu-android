# SmartSpend – Ứng dụng quản lý chi tiêu cá nhân (Android)

Ứng dụng viết bằng **Kotlin + Jetpack Compose**, kiến trúc **MVVM + Repository**, lưu dữ liệu offline bằng **Room SQLite**.

## Điểm chính
- Không có tính năng AI: không chatbot, không nhập bằng giọng nói, không gọi dịch vụ AI.
- Không xin quyền `INTERNET`; toàn bộ dữ liệu nằm trên thiết bị.
- Quét hóa đơn dùng OCR on-device của Google ML Kit (FR04), không gửi ảnh lên máy chủ.
- Đã bổ sung các chức năng còn thiếu: sinh trắc học, mục tiêu tiết kiệm, giao dịch định kỳ, sổ nợ, widget.
- Giao diện Material 3 mới, hỗ trợ sáng/tối, icon ứng dụng riêng.

## Chức năng
| Nhóm | Nội dung |
| :--- | :--- |
| Giao dịch | Thêm/sửa/xóa, tìm kiếm, lọc Hôm nay/Tuần/Tháng/Tất cả, chọn ngày |
| Ví | Nhiều ví, tổng tài sản, thêm ví, chuyển tiền nội bộ |
| Hóa đơn | Chụp ảnh/chọn ảnh, trích xuất số tiền và gợi ý danh mục |
| Ngân sách | Hạn mức theo danh mục, cảnh báo 80% và vượt hạn mức |
| Thống kê | Donut chart tương tác, bar chart, cân đối thu – chi |
| Bảo mật | PIN 4 số, tự khóa khi ở nền, vân tay/khuôn mặt |
| Kế hoạch | Mục tiêu tiết kiệm, giao dịch định kỳ, sổ nợ cho vay/đi vay |
| Tiện ích | CSV UTF-8 BOM, nhắc nhở 20:00, sao lưu/khôi phục `.db`, widget |
| Cảnh báo | Dự báo chi tiêu cuối tháng bằng quy tắc nội bộ |

## Build

- Mở thư mục gốc bằng Android Studio và chọn JDK 17 cho Gradle. Khi chạy từ terminal, đặt `JAVA_HOME` trỏ tới JDK 17 trên máy của bạn.
- Cài **Android SDK Platform 35** và **Android SDK Build-Tools 35.0.0** trong SDK Manager. Android Studio sẽ tạo `local.properties` với đường dẫn Android SDK của từng máy.

Trên Windows, chạy từ thư mục gốc:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

Trên macOS hoặc Linux:

```bash
./gradlew assembleDebug testDebugUnitTest
```

APK debug nằm ở `app/build/outputs/apk/debug/app-debug.apk`. Để chạy kiểm tra tĩnh, dùng tác vụ `lintDebug` với lệnh Gradle Wrapper tương ứng ở trên.

## Cấu trúc chính
```
app/src/main/java/com/example/smartspend
├── data/local          # Room entities, DAO, AppDatabase + migration 2→3
├── data/repository     # Nghiệp vụ, transaction an toàn
├── ui/screens          # Home, Budget, Plan, Statistics, Settings, AddTransaction, Lock
├── ui/viewmodel        # StateFlow, cảnh báo chi tiêu
├── utils               # CSV, backup/restore, OCR, biometric, formatters
├── receiver            # Nhắc nhở hàng ngày + khôi phục sau reboot
└── widget              # Widget màn hình chính
```

## Ghi chú kỹ thuật
- Database phiên bản 3 có migration từ phiên bản 2, không xóa dữ liệu người dùng khi nâng cấp.
- Giao dịch chuyển tiền được đánh dấu `isTransfer` để không làm sai lệch thống kê thu/chi và ngân sách.
- Các thao tác ghi dữ liệu (thêm/sửa/xóa/chuyển tiền) chạy trong `Room.withTransaction`.
- API từ 26 trở lên.
