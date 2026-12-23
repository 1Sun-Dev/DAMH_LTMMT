# 03. Gửi tin không giới hạn tốc độ

**Ngày sửa:** 23/12/2026 · **Trạng thái:** đã sửa, có test

## Lỗi là gì

Một khách chạy script gửi 1000 tin mỗi giây. Server nhận hết: màn hình nhân viên ngập tin, và mỗi tin lại ghi lại cả file phiên nên ổ đĩa cũng bị hành.

## Sau khi sửa, người dùng thấy gì

- Chat bình thường thì không thấy gì khác.
- Gửi quá nhanh thì hiện "Bạn gửi quá nhanh, vui lòng chậm lại". Tin bị chặn vẫn ở trạng thái "đang gửi…" và **tự gửi lại sau**, không mất.
- Cố tình gửi dồn tiếp thì bị ngắt kết nối. Người khác vẫn chat bình thường.

## Sửa thế nào

Giống `express-rate-limit`, dùng cách "xô token": mỗi người có một xô 20 lượt, mỗi tin tốn 1 lượt, mỗi giây được đổ thêm 5 lượt.

1. Chặn ngay ở `MessageRouter`, trước cả khi đọc JSON, nên **mọi loại tin** đều phải đi qua.
2. Đếm theo tài khoản nhân viên hoặc phiên của khách, nên nối lại cũng không được thêm lượt. Chưa đăng nhập thì đếm theo kết nối.
3. Cho dồn 20 tin vì khách vừa có mạng lại sẽ gửi bù nhiều tin một lúc.
4. Bị từ chối quá 50 lần mà chưa chịu nghỉ thì ngắt.
5. Trình duyệt gửi lại tin chờ theo từng đợt 10 tin mỗi 2,5 giây. Gửi trùng cũng không sao vì server lọc theo `cid`.

| File | Việc |
|---|---|
| `security/RateLimiter` | Tính lượt gửi |
| `security/SecurityConfig` | Các con số 5, 20, 50 |
| `handler/MessageRouter` | Chặn trước khi xử lý |
| `web/common.js` (`makeOutboxSender`) | Tự gửi lại tin bị chặn |

## Kiểm chứng

- Test 10: gửi dồn 40 tin thì chỉ khoảng 20 tin được nhận; gửi tiếp thì bị ngắt; khách khác vẫn chat được.
- Thử trên trình duyệt: gửi một lúc 35 tin, 15 tin bị chặn, vài giây sau cả 35 tin tới đủ, đúng thứ tự, không trùng.

## Còn hạn chế

- Chưa giới hạn việc mở nhiều kết nối để tạo hàng loạt phiên khách giả.
- Nếu người dùng gõ tin mới trong lúc tin cũ đang chờ gửi lại, thứ tự có thể bị đảo.
