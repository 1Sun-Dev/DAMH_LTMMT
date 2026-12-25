# Chat hỗ trợ khách hàng – đồ án Lập trình mạng

Khách vào web, chọn phòng ban, chờ tới lượt rồi chat với nhân viên. Server viết bằng **Java thuần** (tự viết HTTP, WebSocket), dữ liệu lưu một file `data/db.json`. Giao diện là React.

Đây là đồ án để vấn đáp: sếp phải tự giải thích được code cho thầy. **Dễ hiểu quan trọng hơn ngắn gọn hay thông minh.**

## Đọc gì trước

| Cần | Mở |
|---|---|
| Mỗi thư mục, mỗi file server là gì | `docs/architecture.md` |
| Một chức năng đi qua những hàm nào, Java so với JS | `docs/luongDi.md` |
| Giao thức, tài khoản demo, chạy trên 2 máy | `README.md` |
| Các lỗi bảo mật đã sửa | `docs/security/` |

## Cách làm việc với sếp

- Sếp biết React, Express, nginx, pm2; **không thạo Java**. Giải thích Java bằng cách so với JS/Express.
- Nói người dùng thấy gì trước, rồi mới tới code. Hỏi sếp chốt cũng hỏi bằng tình huống người dùng.
- Sếp hỏi thì trả lời, chưa sửa code. Sếp nói "làm", "sửa", "đổi" thì mới sửa, và chỉ sửa đúng phần đó.
- Ý của thầy trong issue GitHub là gợi ý, không phải danh sách đầy đủ. Hiểu ý rồi đề xuất thêm, để sếp chọn.
- Báo xong phải nói rõ: đã kiểm tra gì, còn thiếu gì, đã commit chưa.
- Sếp đưa ra quy ước mới thì ghi vào file này.

## Chạy và kiểm tra

```bash
./run.sh                 # Windows: run.bat, mở http://localhost:8080
./test.sh                # Windows: test.bat, test server
cd frontend
npm run dev              # xem giao diện ở cổng 5173, cần server chạy ở 8080
npm run lint
npm test
npm run build            # build ra web-dist/ cho server phục vụ
```

- Sửa server thì test server phải đạt hết. Sửa giao diện thì chạy đủ lint, test, build. Chưa đạt thì chưa báo xong.
- Thêm chức năng hoặc sửa lỗi ở server thì thêm test vào `test/ChatTest.java`.
- Chạy thử tay thì dùng cổng khác và `--data` trỏ tới thư mục tạm, không đụng `data/` thật.

## Server (`Backend/`)

Xếp theo mẫu ScholarGo, một tin đi theo đường:

```
net → express → routes → middlewares → controllers → services → models
```

- `controllers/` đọc `req`, chuẩn hóa dữ liệu bằng `Input`, gọi service, trả `res`. Không gọi `req.text(...)` rồi đưa thẳng cho service.
- Service nhận dữ liệu đã sạch, chỉ kiểm tra nghiệp vụ (trùng tên, đúng quyền, phiên còn mở).
- `services/` quyết định nghiệp vụ, không đọc hay ghi file.
- `models/` là chỗ duy nhất giữ và lưu dữ liệu. Mọi bảng nằm trong một file `data/db.json`; muốn sửa tay thì tắt server trước.
- `express/` là phần tự viết thay thư viện Express, `net/` là phần mạng. Thêm chức năng thì không cần sửa hai thư mục này.

**Thêm một chức năng:**
1. Thêm một dòng trong `routes/`: `router.on("ten_lenh", Auth::staff, XController::ham)`.
   Ghi luôn quyền của lệnh đó vào test 29 và bảng phân quyền trong `README.md`.
2. Viết hàm ở controller, rồi ở service.
3. Thêm test. Cập nhật giao thức trong `README.md` và bảng luồng trong `docs/luongDi.md`. Có file mới thì thêm vào `docs/architecture.md`.

**Viết code Java:**
- Mỗi dòng một hành động. Không gộp 2, 3 việc vào một dòng, không lồng nhiều lời gọi hàm.
- `if`, `for` luôn có `{ }` và xuống dòng. Không dùng stream. Tên biến viết đầy đủ.
- Hàm ngắn, làm một việc. Chú thích tiếng Việt, nói **vì sao** chứ không lặp lại code.
- Báo lỗi cho người dùng bằng `throw new AppError(Errors.X)`. Câu chữ để ở `constants/Errors`, con số để ở `configs/Config`.
- Ít log: chỉ khởi động, kết nối mới, cảnh báo, lỗi. Không in mật khẩu, token, nội dung chat.
- Chỉ dùng thư viện chuẩn của Java 11. Muốn thêm thư viện hay database phải hỏi sếp, vì đồ án cam kết không dùng.

**Khoá:** `Router` tự giữ `Database.LOCK` khi xử lý mỗi tin, nên service cứ viết bình thường. Việc chậm như băm mật khẩu thì khai báo bằng `router.onSlow` và tự khoá trong service. Không tạo khoá khác cho dữ liệu chung.

## Vai trò và quyền

- 3 role: khách, nhân viên, quản lý. Ai cũng phải đăng nhập; mọi vai trò dùng chung trang `/login`, server tự nhận ra vai trò; khách tự đăng ký ở đó. Tên đăng nhập không trùng giữa khách và nhân viên. Phòng ban **không phải** role, chỉ là hàng đợi riêng, danh sách ở bảng `departments` trong `data/db.json`.
- Role lấy từ tài khoản lưu ở server, không bao giờ tin role hay `sessionId` do trình duyệt tự khai.
- Quyền kiểm tra ở `middlewares/Auth`, dữ liệu được xem lọc ở `ViewService`. Ẩn nút trên giao diện không tính là phân quyền.

## Giao diện (`frontend/`)

- Theo quy ước FE của ScholarGo: React, Tailwind, Redux Toolkit. Một `index.html`, chuyển trang trong `src/App.jsx`: `/` giới thiệu, `/login` đăng nhập chung, `/chat` khách, `/agent` nhân viên và quản lý.
- `pages/<trang>/{index.jsx,components,hooks,helpers,constants}`; mỗi component một thư mục có `index.jsx`; import bằng `~/`; tên camelCase.
- `services/` lo mạng, `store/slices/` lo trạng thái, component chỉ vẽ. Token không đưa vào Redux.
- Component ≤ 200 dòng, hook ≤ 150. Không ternary lồng trong JSX, không `[Npx]`, không mã màu trong className: thêm token ở `tailwind.config.js`.
- Màu gốc chỉ khai báo ở `src/index.css`. Ngọc (`primary`) làm nền thì chữ mực; chữ màu ngọc thì dùng `primary-deep`. Icon chỉ dùng heroicons.
- Màn chat giữ khung kiểu Zalo: thanh hẹp + cột danh sách + khung chat.
- Hàm thuần và slice phải có test trong `tests/`. Không sửa tay `web-dist/`.

## Tài liệu

- Mỗi lỗi bảo mật đã sửa là **một file riêng** trong `docs/security/`, đặt tên `NN-ten-loi.md`. Không gộp nhiều lỗi vào một file.
- Mỗi file gồm: lỗi là gì, người dùng thấy gì sau khi sửa, sửa thế nào, kiểm chứng, còn hạn chế. Chỉ ghi lỗi đã sửa thật và đã test.
- Đổi tên file hay thư mục thì sửa luôn mọi chỗ nhắc tên cũ trong `README.md` và `docs/`.

## Git

- Chỉ commit, push, merge khi sếp bảo.
- Mỗi việc một nhánh tách từ `dev`, xong thì merge vào `dev`. Không đụng `main` nếu sếp chưa nói.
- Commit viết tiếng Việt, có mục **ĐÃ LÀM** và **CHƯA LÀM** để sau này đọc lại biết còn nợ gì.
- Có thể có phiên Claude khác làm chung thư mục này. Chạy `git status` trước khi sửa, không ghi đè hay commit phần của phiên khác khi chưa hỏi.
