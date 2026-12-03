# Glass Widget 4x4 (Android)

App Widget 4x4 phong cách kính mờ gồm:
- Đồng hồ giờ:phút:giây chạy thời gian thực (`TextClock`)
- Lịch dương + Lịch âm Việt Nam chính xác + dãy lịch 7 ngày trong tuần (T2–CN)
- Tên máy, nút làm mới nhanh, 4 thẻ thông số: **Pin**, **Nhiệt độ**, **RAM**, **Ổ cứng**
- Khung hiển thị tin nhắn mới nhất từ **Messenger** và **Zalo** (chạm mở thẳng app/cuộc trò chuyện, tự xóa khi bạn đã đọc)

## Cách 1: Xuất file APK miễn phí trên GitHub (Không cần máy tính)
1. Tạo 1 repository mới trên [github.com](https://github.com) (đặt Public hoặc Private đều được).
2. Giải nén file zip này và upload toàn bộ các thư mục/file lên repository đó (giữ nguyên thư mục `.github/workflows/build-apk.yml`).
3. Vào tab **Actions** -> chọn workflow **Build GlassWidget 4x4 APK** -> bấm **Run workflow** (hoặc chờ nó tự chạy).
4. Sau khoảng 2 phút khi hiện tích xanh, bấm vào bản chạy đó -> kéo xuống mục **Artifacts** -> tải **GlassWidget4x4-APK** về giải nén lấy `app-debug.apk` và cài lên điện thoại.

## Cách 2: Mở bằng Android Studio (Trên máy tính)
1. Giải nén file zip này.
2. Mở **Android Studio** -> **Open** -> chọn thư mục `GlassWidget4x4`.
3. Chờ Gradle tải xong -> cắm điện thoại Android (đã bật Gỡ lỗi USB) -> bấm **Run (▶)** hoặc chọn menu **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
