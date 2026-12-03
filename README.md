# Widget Pro 4x4 v6.0 (Android)

Bản nâng cấp v6.0 (giữ nguyên chữ ký khóa cố định từ v4/v5 -> cài đè cập nhật thẳng):
1. **4 nút `Bung tất cả` / `Mess X` / `Zalo Y` / `Xóa` to và rõ hơn (`10.5sp` bold)**, đồng thời thu gọn thẻ tin nhắn bên dưới cho thanh thoát.
2. **Sửa triệt để lỗi đếm `Mess` / `Zalo` bị đứng số (lệch với danh sách):** dùng API `RemoteCollectionItems` đồng bộ nguyên tử trên Android 12+ + chạy cập nhật trên Main Thread + `commit()` bộ nhớ đệm -> nhận người thứ 3, 4 hay tin thứ 6, 10, 50 đều nhảy số và cập nhật tức thì liên tục.
3. **Phóng to Đồng hồ (`34sp`) & Lịch tuần (`14sp`)** ở nửa trên, cân đối lại khung tin nhắn ở nửa dưới.
4. **Chạm mục nào mở đúng App đó:** Đồng hồ → App Đồng hồ, Ngày & Lịch tuần → App Lịch, Thời tiết → App Thời tiết, Pin/Nhiệt độ → Cài đặt Pin, RAM → Trình quản lý/Ứng dụng, Ổ cứng → Bộ nhớ, Tên máy → Giới thiệu điện thoại, Mess → Messenger, Zalo → Zalo, Bánh răng ⚙ → Cài đặt Widget Pro.
