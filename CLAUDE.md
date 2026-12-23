# Quy ước của project

## Tổ chức code
- Mỗi file một chức năng. Đường đi của một tin: `net` → `handler` → `service` (hỏi quyền ở `security`) → `store`; dữ liệu RAM ở `model`.
- Thêm chức năng: tạo file trong `service/`, rồi thêm một dòng `.on("type", ...)` trong `ChatApp`.
- Dữ liệu dùng chung chỉ đọc/ghi trong `synchronized (state)`. Không tạo khoá riêng cho từng service.

## Tài liệu bảo mật
- Mỗi lỗi bảo mật đã sửa là **một file riêng** trong `docs/security/`, đặt tên `NN-ten-loi.md`. Không gộp nhiều lỗi vào một file.
- Mỗi file gồm: lỗi là gì, người dùng thấy gì sau khi sửa, sửa thế nào, kiểm chứng, còn hạn chế.
- Chỉ ghi lỗi đã sửa thật và đã test.

## Test
- `test.bat` hoặc `./test.sh` phải đạt hết trước khi báo xong.
