# 01. Token khách không bao giờ hết hạn

**Ngày sửa:** 23/12/2026 · **Trạng thái:** đã sửa, có test

## Lỗi là gì

Lan chat hỗ trợ ở quán net rồi đóng tab đi về. Người ngồi sau mở lại trang là đọc được cả đoạn chat của Lan và nhắn tiếp dưới tên Lan.

Token của khách nằm trong `localStorage`, đóng tab không mất. Server thì nhận token đó mãi mãi và không có lệnh nào để hủy. Nút "Bắt đầu phiên mới" chỉ xóa ở trình duyệt, server vẫn nhận token cũ.

## Sau khi sửa, người dùng thấy gì

- Có nút **Thoát**. Bấm vào thì phiên kết thúc, đoạn chat bị xóa khỏi máy, và token cũ mất hiệu lực ngay.
- Quên bấm Thoát thì sau **24 giờ** kể từ lần hoạt động cuối, token tự hết hạn.
- Đang mở trang thì không bị đá ra. Rớt mạng hoặc tải lại trang vẫn vào lại được như cũ.

## Sửa thế nào

1. Mỗi tài khoản khách có `tokenExpiresAt`, giống `expiresIn` của JWT nhưng do server giữ. Hạn được lưu xuống file nên khởi động lại server vẫn còn.
2. Khách nhắn tin, kết nối lại hoặc rời đi thì hạn được tính lại từ lúc đó.
3. Khi có người đưa token để vào lại, server kiểm tra hạn trước. Hết hạn thì xóa token và trả `resume_failed`.
4. Bấm Thoát thì trình duyệt gửi `leave`. Server kết thúc phiên, xóa token, rồi trả `left` để trình duyệt xóa `localStorage`.

| File | Việc |
|---|---|
| `services/CustomerTokenService` | Cấp, gia hạn, kiểm tra hạn, thu hồi token |
| `configs/Config` | Con số 24 giờ |
| `services/CustomerService` (`leave`) | Xử lý nút Thoát |
| `services/AuthService` (`resume`) | Kiểm tra hạn khi vào lại |
| `frontend/src/services/customerChat` (`leave`) | Nút Thoát |

## Kiểm chứng

- Test 8: hết hạn thì không vào được, đang mở trang thì không bị đá, bấm Thoát rồi dùng lại token cũ thì bị từ chối.
- Thử trên trình duyệt: bấm Thoát xong `localStorage` trống, token cũ bị từ chối.

## Còn hạn chế

- Khách **quên bấm Thoát** thì trong 24 giờ người sau vẫn vào được. Muốn chặt hơn thì giảm số giờ trong `Config`.
- Đang mất mạng mà bấm Thoát thì chỉ xóa được phía trình duyệt; token trên server chờ tự hết hạn, và phiên chat chưa kết thúc. Khách đăng nhập lại thì token cũ mất hiệu lực.
- Token nhân viên chưa có hạn. Nó mất hiệu lực khi đăng xuất, đăng nhập lại hoặc server khởi động lại.
