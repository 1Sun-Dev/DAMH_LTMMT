# Báo cáo tính năng bổ sung

Nhánh `feature/nhan-tin-kieu-zalo`, so với nhánh `dev` ngày 30/12/2026.

✅ đã làm xong, ⬜ chưa làm. Cột **Kiểm tra** ghi số thứ tự test trong `test/ChatTest.java`; "Trình duyệt" là đã bấm thử trên giao diện thật với server tạm.

## 1. Nhắn tin kiểu Zalo

| STT | Tính năng | Ai dùng | Người dùng thấy gì | Xong | Kiểm tra |
|---|---|---|---|:---:|---|
| 1 | Nhân viên xem tin cũ | Nhân viên, quản lý | Khách đóng phiên rồi mở lại, hoặc sang phòng khác, nhân viên đang tiếp kéo lên vẫn thấy các cuộc trước. Hết tiếp là hết quyền xem | ✅ | Test 34, trình duyệt |
| 2 | Thả cảm xúc | Khách, nhân viên | Chọn 1 trong 6 cảm xúc cho một tin, bấm lại thì bỏ | ✅ | Test 35, trình duyệt |
| 3 | Trả lời trích dẫn | Khách, nhân viên | Tin gửi đi kèm đoạn trích của tin gốc, bấm vào thì nhảy tới tin gốc | ✅ | Test 35, trình duyệt |
| 4 | Thu hồi tin nhắn | Khách, nhân viên | Hai bên cùng thấy tin đã được thu hồi. Server xóa hẳn chữ và ảnh | ✅ | Test 35, trình duyệt |
| 5 | Ghim tin nhắn | Khách, nhân viên | Một tin quan trọng nằm trên đầu khung chat, hai bên cùng thấy | ✅ | Test 35, trình duyệt |
| 6 | Tìm trong cuộc chat | Cả 3 vai trò | Gõ không dấu vẫn ra, tìm cả trong cuộc cũ | ✅ | Test giao diện, trình duyệt |
| 7 | Chụp màn hình, dán ảnh Ctrl+V | Khách, nhân viên | Xem lại ảnh rồi mới gửi. Nút chụp chỉ hiện ở `localhost` hoặc HTTPS | ✅ | Trình duyệt, dùng màn hình giả lập |

## 2. Quản lý điều hành

| STT | Tính năng | Ai dùng | Người dùng thấy gì | Xong | Kiểm tra |
|---|---|---|---|:---:|---|
| 8 | Chỉnh số khách tối đa | Quản lý | Bấm − hoặc + cho từng nhân viên (1 đến 20). Tăng thì khách đang chờ vào ngay, giảm thì không ai bị đuổi | ✅ | Test 36, trình duyệt |
| 9 | Đặt lại mật khẩu nhân viên | Quản lý | Nhân viên bị đăng xuất ngay, đăng nhập bằng mật khẩu tạm rồi phải đổi mật khẩu mới được làm việc | ✅ | Test 37, trình duyệt |
| 10 | Sửa thông tin nhân viên | Quản lý | Đổi họ tên, chuyển phòng. Khách đang chat vẫn được tiếp cho xong | ✅ | Test 38 |
| 11 | Tra cứu chat đã kết thúc | Quản lý | Tìm theo tên khách, vấn đề, phòng, nhân viên, ngày rồi mở ra đọc lại | ✅ | Test 39, trình duyệt |
| 12 | Báo cáo | Quản lý | Số cuộc chat, khách bỏ hàng, thời gian chờ, điểm sao, lời nhận xét; biểu đồ theo ngày | ✅ | Test 40, trình duyệt |
| 13 | Nhật ký thao tác | Quản lý | Quản lý nào đã làm gì, lúc nào. Không có lệnh sửa hay xóa | ✅ | Test 41, trình duyệt |

## 3. Quản lý cài đặt

| STT | Tính năng | Ai dùng | Người dùng thấy gì | Xong | Kiểm tra |
|---|---|---|---|:---:|---|
| 14 | Thêm, đổi tên, ẩn phòng ban | Quản lý | Làm ngay trên web. Phòng ẩn không nhận khách mới, cuộc đang mở vẫn chạy | ✅ | Test 42; trình duyệt mới thử phần thêm |
| 15 | Cảnh báo khách chờ lâu | Nhân viên, quản lý | Chờ từ 5 phút thì hiện chữ đỏ kèm dấu cảnh báo, quản lý có thêm dải báo đỏ | ✅ | Test giao diện, trình duyệt |
| 16 | Giờ làm việc | Quản lý đặt, khách thấy | Ngoài giờ thì khách được mời để lại lời nhắn, vẫn nhắn được nếu có người trực | ✅ | Test 43, trình duyệt |
| 17 | Câu trả lời mẫu | Quản lý soạn, nhân viên dùng | Bấm một câu là chữ vào ô nhập, sửa lại rồi mới gửi | ✅ | Test 43, trình duyệt |
| 18 | Chặn khách spam | Quản lý | Khách bị đăng xuất, mọi cuộc chat kết thúc, không đăng nhập lại được tới khi bỏ chặn | ✅ | Test 44, trình duyệt |

## 4. Kết quả kiểm tra

| Hạng mục | Kết quả | Đạt |
|---|---|:---:|
| Test server (`./test.sh`) | 44/44 | ✅ |
| Test giao diện (`npm test`) | 86/86 | ✅ |
| Lint và build giao diện | Không lỗi | ✅ |
| Phân quyền từng lệnh mới | Có trong test 29, sai vai trò thì bị chặn | ✅ |
| Màn quản lý ở cỡ điện thoại | Tra cứu, Báo cáo, Nhật ký, Cài đặt không tràn ngang | ✅ |

## 5. Chưa làm

| STT | Việc | Vì sao cần | Xong |
|---|---|---|:---:|
| 1 | HTTPS/WSS | Chung Wi-Fi vẫn nghe lén được tin nhắn và token | ⬜ |
| 2 | Deploy lên Linux | Hiện mới chạy trên máy cá nhân | ⬜ |
| 3 | Sao lưu `db.json` tự động | Hỏng file là mất dữ liệu | ⬜ |
| 4 | Đăng nhập 2 lớp cho quản lý, hạn token nhân viên | Lộ mật khẩu hoặc token thì người khác vào được | ⬜ |
| 5 | Giới hạn số tài khoản mới theo IP | Khách bị chặn vẫn đăng ký được tài khoản khác | ⬜ |
| 6 | Khách tự lấy lại mật khẩu | Khách quên mật khẩu thì phải tạo tài khoản mới | ⬜ |

**Lưu ý:** cuộc chat có từ trước bản này không lưu giờ nhân viên nhận khách, nên không được tính vào thời gian chờ và trả lời trung bình trong báo cáo.
