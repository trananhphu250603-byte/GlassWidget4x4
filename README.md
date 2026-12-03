# Widget Pro 4x4 v8.0 (Android)

Bản nâng cấp v8.0 (giữ nguyên chữ ký khóa cố định từ v4–v7 -> cài đè cập nhật thẳng):
1. **Chạm 1 lần hiện Popup nổi độc lập, chạm 2 lần mở thẳng Messenger/Zalo:**
   - Tách `MessagePreviewActivity` sang task độc lập (`taskAffinity=""`, `singleInstance`, `noHistory`) để chạm tin nhắn trên widget **chỉ nổi thẻ xem trước trực tiếp trên hình nền màn hình chính**, tuyệt đối không kéo giao diện app Widget Pro 4x4 lên phía sau.
   - Nhấn 2 lần liên tiếp vào thẻ tin nhắn (hoặc nhấn thêm lần nữa vào nội dung tin trong popup) sẽ nhảy thẳng vào đoạn chat Messenger / Zalo tương ứng.
2. **Quyền Vị trí "Luôn cho phép" (`ACCESS_BACKGROUND_LOCATION` + `ACCESS_FINE_LOCATION`):**
   - Bổ sung mục kiểm tra & nút cấp quyền **Vị trí 'Luôn cho phép'** ngay trong tab **Bản quyền** và tab **Thời tiết**, tự động định vị GPS dưới nền và đổi tọa độ thành tên quận/thành phố tiếng Việt thực tế.
3. **Bộ 12 icon thời tiết 3D chân thật (Ngày & Đêm):**
   - Tự động phân biệt ngày/đêm (`is_day`) với 12 biểu tượng 3D ánh sáng khối: Nắng quang, Đêm trăng sao, Nắng nhẹ có mây, Trăng mây đêm, Có mây ngày/đêm, Nhiều mây, Sương mù, Mưa phùn, Mưa rào ban ngày, Mưa lớn và Mưa dông sấm sét.
