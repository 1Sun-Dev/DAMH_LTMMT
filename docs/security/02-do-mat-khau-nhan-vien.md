# 02. Dò mật khẩu nhân viên không giới hạn

**Ngày sửa:** 23/12/2026 · **Trạng thái:** đã sửa, có test

## Lỗi là gì

Kẻ xấu đoán mật khẩu của `nv1`. Sai 5 lần thì bị ngắt kết nối, nhưng nối lại là được đoán tiếp 5 lần nữa. Viết một đoạn script là đoán được mãi.

Nguyên nhân: số lần sai được đếm **theo kết nối**, mà kết nối mới thì đếm lại từ 0.

## Sau khi sửa, người dùng thấy gì

- Sai 5 lần thì hiện "Sai quá nhiều lần. Vui lòng thử lại sau 5 phút."
- Trong lúc chờ, nối lại hay nhập đúng mật khẩu cũng chưa vào được. Hết giờ thì đăng nhập bình thường.
- Nhân viên khác không bị ảnh hưởng.

## Sửa thế nào

1. Đếm theo cặp **tài khoản + IP**. Nếu khóa hẳn tài khoản, kẻ xấu chỉ cần cố tình gõ sai là nhân viên thật ở máy khác cũng không vào được.
2. Lượt thử bị trừ **trước** khi kiểm tra mật khẩu. Nếu trừ sau, kẻ xấu mở 100 kết nối thử cùng lúc thì cả 100 đều lọt.
3. Đang bị chặn thì server không băm mật khẩu nữa, nên không tốn CPU cho kẻ dò.
4. Tên không tồn tại cũng bị đếm y hệt, để không lộ tài khoản nào có thật.

| File | Việc |
|---|---|
| `services/LoginLockService` | Đếm lần sai, chặn tạm |
| `configs/Config` | Con số 5 lần, 5 phút |
| `services/PasswordService` | Hỏi `LoginLockService` trước khi kiểm tra mật khẩu, dùng cho cả khách và nhân viên |
| `net/WebSocketConnection` | Thêm trường `ip` |

## Kiểm chứng

- Test 9: 8 kết nối thử sai song song, rồi nối lại với mật khẩu đúng vẫn bị chặn; `nv2` vẫn vào được; hết giờ thì `nv1` vào được.
- Test 17: tài khoản khách cũng bị chặn sau 5 lần sai. Khách và nhân viên dùng chung một lệnh `login` nên chung một cách chặn.
- Thử trên trình duyệt: lần sai thứ 5 hiện thông báo chờ 5 phút.

## Còn hạn chế

- **Khi deploy sau nginx phải sửa thêm:** lúc đó server thấy mọi người đều có IP `127.0.0.1`, nên một kẻ gõ sai sẽ chặn luôn nhân viên thật. Cần đọc IP thật từ `X-Forwarded-For`, và chỉ tin header này khi nó do nginx gửi.
- Hai người chung một mạng (chung IP) có thể làm nhau phải chờ.
- Kẻ có nhiều IP vẫn thử được 5 lần trên mỗi IP.
- Bộ đếm nằm trong RAM, khởi động lại server là đếm lại.
