# 04. Nhân viên nào cũng thấy mọi khách đang chờ

**Ngày sửa:** 24/12/2026 · **Trạng thái:** đã sửa, có test

## Lỗi là gì

Khách ghi vấn đề "thẻ của tôi bị trừ tiền hai lần" cho phòng Thanh toán. Nhân viên phòng Kỹ thuật đang online cũng đọc được tên và vấn đề đó, dù không phụ trách.

Nguyên nhân: server gửi cùng một danh sách hàng đợi cho tất cả nhân viên.

## Sau khi sửa, người dùng thấy gì

- Nhân viên chỉ thấy khách đang chờ và lời nhắn của **phòng mình**.
- Quản lý thấy mọi phòng, nhưng không chen được vào phiên chat của nhân viên.
- Khách hoặc nhân viên gọi lệnh của quản lý thì bị báo "Không có quyền thực hiện lệnh này".

## Sửa thế nào

1. Tài khoản có thêm `role` và `department`, lưu ở server. Trình duyệt tự gửi lên `role: "manager"` cũng bị bỏ qua.
2. Mỗi route khai báo ai được gọi, giống `requireRole(...)` bên Express: `router.on("agent_set_disabled", Auth::manager, ...)`.
3. Trước khi gửi danh sách, server lọc theo từng người nhận bằng `ViewService.canSee`. Dữ liệu phòng khác không hề được gửi xuống, chứ không phải gửi rồi ẩn trên giao diện.

| File | Việc |
|---|---|
| `middlewares/Auth` | Kiểm tra vai trò |
| `routes/*` | Khai báo ai được gọi lệnh nào |
| `services/ViewService` | Lọc hàng đợi, lời nhắn, danh sách nhân viên theo người xem |

## Kiểm chứng

- Test 11: nhân viên Tư vấn không nhận được khách phòng Kỹ thuật và Thanh toán, quản lý thấy đủ.
- Test 13: chỉ phòng Bảo hành và quản lý thấy lời nhắn của phòng Bảo hành; phòng khác bấm xử lý thì bị từ chối.
- Test 15: khách và nhân viên tự xưng quản lý đều bị từ chối.

## Còn hạn chế

- Nhân viên vẫn thấy tên, phòng và trạng thái online của mọi đồng nghiệp, vì cần để chuyển khách.
- Khi được chuyển khách, nhân viên mới đọc được toàn bộ đoạn chat trước đó.
- Ai chưa đăng nhập cũng xem được mỗi phòng đang có bao nhiêu người chờ (không có tên).
