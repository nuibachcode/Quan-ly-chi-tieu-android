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
| Ví | Nhiều ví, tổng tài sản, thêm/đổi tên/xóa ví, chuyển tiền nội bộ (hủy được cả hai chiều) |
| Hóa đơn | Chụp ảnh/chọn ảnh, trích xuất số tiền và gợi ý danh mục |
| Ngân sách | Hạn mức theo danh mục, cảnh báo 80% và vượt hạn mức |
| Thống kê | Xem theo từng tháng, xu hướng 6 tháng, donut chart tương tác, bar chart, cân đối thu – chi |
| Bảo mật | PIN 4 số (băm PBKDF2, khóa tạm khi nhập sai 5 lần), tự khóa sau 60 giây ở nền, vân tay/khuôn mặt |
| Kế hoạch | Mục tiêu tiết kiệm và sổ nợ liên kết với số dư ví, giao dịch định kỳ có ghi bù tháng bị lỡ |
| Tiện ích | CSV UTF-8 BOM, nhắc nhở 20:00, sao lưu/khôi phục `.db`, widget |
| Cảnh báo | Dự báo chi tiêu cuối tháng bằng quy tắc nội bộ |

## Build

- Mở thư mục gốc bằng Android Studio và chọn **JDK 17 hoặc 21** cho Gradle (Settings > Build Tools > Gradle > Gradle JDK). Gradle 8.11.1 **không chạy được trên JDK 25**: nếu build dừng ngay với thông báo chỉ có số phiên bản như `25.0.2` thì cần đổi JDK. Khi chạy từ terminal, đặt `JAVA_HOME` trỏ tới JDK 17 hoặc 21.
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
├── data/local          # Room entities, DAO, AppDatabase + migration 2→3→4
├── data/repository     # Nghiệp vụ, transaction an toàn
├── domain              # Quy tắc tài chính, lịch định kỳ, phân tích hóa đơn (thuần Kotlin, test được)
├── ui/components        # Ô nhập tiền, bộ chọn ví dùng chung
├── ui/screens          # Home, Budget, Plan, Statistics, Settings, AddTransaction, Lock
├── ui/viewmodel        # StateFlow, cảnh báo chi tiêu
├── utils               # CSV, backup/restore, OCR, PIN, biometric, ngày tháng, formatters
├── receiver            # Nhắc nhở hàng ngày + khôi phục sau reboot
└── widget              # Widget màn hình chính
```

## Ghi chú kỹ thuật
- Database phiên bản 4 có migration từ phiên bản 2 và 3, không xóa dữ liệu người dùng khi nâng cấp.
- Giao dịch chuyển tiền, tiết kiệm và vay nợ được đánh dấu `isTransfer` để không làm sai lệch thống kê thu/chi và ngân sách.
- Các thao tác ghi dữ liệu (thêm/sửa/xóa/chuyển tiền) chạy trong `Room.withTransaction`.
- Số dư được kiểm tra trong repository, cùng transaction với thao tác ghi, nên UI không thể bỏ qua.
- Tiền VNĐ là số nguyên, tối đa 12 chữ số; kiểu `Double` biểu diễn chính xác số nguyên tới 2^53 nên không có sai số làm tròn.
- Khôi phục sao lưu mở thử file bằng Room trước khi thay dữ liệu; file hỏng không làm mất dữ liệu đang dùng.
- API từ 26 trở lên.

## Kiểm thử
`testDebugUnitTest` chạy trên JVM, không cần máy ảo:
- `DomainRulesTest`, `FinanceLogicTest`: ngày tháng, lịch định kỳ, dự báo, đọc hóa đơn, CSV.
- `DatabaseTest` (Robolectric): số dư ví, chuyển tiền, tiết kiệm, nợ, migration 3→4, khôi phục, PIN.
- `ScreensTest` (Robolectric): dựng các màn hình và lưu ảnh vào `app/build/screenshots`.
