# Cấu trúc BE: mỗi thư mục là gì

Toàn bộ BE nằm trong `Backend/`. Hãy hình dung nó là **một phòng khám**: khách tới, gặp bảo vệ, được chỉ đúng quầy, bác sĩ khám, hồ sơ cất vào tủ.

```
                     Khách bấm nút trên trình duyệt
                                  │
  net/            Cửa ra vào      │  nhận dữ liệu từ mạng
  express/        Người chỉ đường │  xem lệnh tên gì, đưa tới đúng chỗ
  routes/         Bảng chỉ dẫn    │  lệnh nào thì ai được vào, vào quầy nào
  middlewares/    Bảo vệ          │  bạn là ai, có được vào không?
  controllers/    Quầy tiếp nhận  │  đọc giấy tờ, sửa cho đúng mẫu, chuyển đi
  services/       Bác sĩ          │  làm việc thật sự
  models/         Tủ hồ sơ        ▼  tìm, thêm, cất dữ liệu
                              file data/db.json
```

Các thư mục còn lại đứng bên cạnh để hỗ trợ:

```
  entities/       Mẫu giấy tờ     hồ sơ khách gồm những ô nào
  jobs/           Người đi tuần   cứ mỗi giây đi kiểm tra một vòng
  configs/        Bảng quy định   chờ bao lâu, tối đa mấy khách
  constants/      Câu soạn sẵn    các câu báo lỗi
  utils/          Hộp dụng cụ     băm mật khẩu, đọc JSON, ghi log
```

## Muốn làm gì thì mở thư mục nào

| Sếp muốn | Mở |
|---|---|
| Biết hệ thống có những chức năng gì | `routes/` |
| Biết một chức năng chạy ra sao | `services/` |
| Biết ai được làm gì | `middlewares/Auth` |
| Đổi con số (3 khách, 5 phút, 24 giờ) | `configs/Config` |
| Đổi câu báo lỗi | `constants/Errors` |
| Biết dữ liệu lưu ở đâu | `models/` |
| Trả lời thầy về TCP, WebSocket | `net/` |

## Cây thư mục đầy đủ

```
Backend/
├── Main.java                     Bật server: đọc cổng, thư mục dữ liệu (như server.js)
├── ChatApp.java                  Nối các phần lại rồi chạy (như app.js)
│
├── routes/                       LỆNH NÀO, AI ĐƯỢC GỌI, VÀO HÀM NÀO
│   ├── Routes.java               Gom mọi route lại
│   ├── AuthRoutes.java           Đăng nhập, đăng ký, đăng xuất, vào lại
│   ├── CustomerRoutes.java       Khách xem phòng, vào hàng đợi, chấm sao, thoát
│   ├── ChatRoutes.java           Gửi tin, đang gõ, đã xem, kết thúc, chuyển khách
│   ├── NoteRoutes.java           Để lại lời nhắn, đánh dấu đã xử lý
│   ├── ShiftRoutes.java          Nhân viên tạm nghỉ, nhận khách lại
│   ├── ManagerRoutes.java        Thêm, sửa, khóa nhân viên, đặt lại mật khẩu; xem và giao lại cuộc chat; giám sát mạng
│   ├── ReportRoutes.java         Quản lý tra cứu chat cũ, báo cáo, nhật ký
│   ├── SettingRoutes.java        Quản lý sửa phòng ban, giờ làm, câu mẫu, chặn khách
│   ├── ProfileRoutes.java        Sửa profile, đổi mật khẩu, bỏ ảnh đại diện
│   ├── AnnouncementRoutes.java   Quản lý gửi thông báo, nhân viên bấm đã đọc
│   └── MediaRoutes.java          POST /upload gửi ảnh/video, POST /avatar đổi ảnh đại diện, GET /files/<mã> xem lại
│
├── middlewares/                  CHẶN TRƯỚC KHI VÀO
│   ├── Auth.java                 Khách, nhân viên hay quản lý? Không đúng thì chặn
│   ├── RateLimiter.java          Gửi quá nhanh thì chặn (như express-rate-limit)
│   └── TokenAuth.java            Cho yêu cầu HTTP: đọc token ở header Authorization (như middleware JWT)
│
├── controllers/                  ĐỌC VÀ LÀM SẠCH req, GỌI SERVICE, TRẢ res
│   ├── Input.java                Chuẩn hóa dữ liệu gửi lên (như Joi, Zod)
│   ├── AuthController.java
│   ├── CustomerController.java
│   ├── ChatController.java
│   ├── NoteController.java
│   ├── ShiftController.java
│   ├── ManagerController.java
│   ├── MonitorController.java    Quản lý mở, đóng mục Mạng
│   ├── ReportController.java     Đọc khoảng ngày, điều kiện tìm
│   ├── SettingController.java    Đọc các form ở mục Cài đặt
│   ├── ProfileController.java    Đọc tên, số điện thoại, email, mật khẩu cho trang profile
│   ├── AnnouncementController.java Đọc người nhận, nội dung thông báo
│   └── MediaController.java      Nhận file tải lên, trả file về (HTTP)
│
├── services/                     NGHIỆP VỤ, phần quan trọng nhất
│   ├── AuthService.java          Đăng nhập chung mọi vai trò, khách đăng ký; vào lại bằng token
│   ├── PasswordService.java      Kiểm tra mật khẩu, dùng chung cho mọi vai trò
│   ├── LoginLockService.java     Sai mật khẩu 5 lần thì bắt chờ 5 phút
│   ├── CustomerTokenService.java Cấp, gia hạn, thu hồi token của khách
│   ├── ConnectionService.java    Có người online, có người rớt mạng thì làm gì
│   ├── CustomerService.java      Khách vào hàng đợi, khách bấm Thoát
│   ├── QueueService.java         Hàng đợi từng phòng, giao khách cho nhân viên rảnh
│   ├── HistoryService.java       Chat cũ: khách xem của mình, nhân viên xem của khách đang tiếp
│   ├── SessionService.java       Tìm và kết thúc phiên chat
│   ├── ChatService.java          Gửi tin, chống trùng tin
│   ├── MessageService.java       Thả cảm xúc, thu hồi, ghim một tin đã gửi
│   ├── MediaService.java         Gửi ảnh/video vào cuộc chat, đổi ảnh đại diện, ai được xem file nào
│   ├── ProfileService.java       Profile của cả 3 vai trò: tên, số điện thoại, email, mật khẩu, ảnh
│   ├── AnnouncementService.java  Gửi thông báo, ai đã đọc
│   ├── ReminderService.java      Nhắc nhân viên bỏ quên khách, báo quản lý khi quá lâu
│   ├── BotService.java           Trợ lý tự động trả lời khách đang chờ
│   ├── FaqMatcher.java           So tin của khách với từ khóa (bỏ dấu, khớp trọn cụm)
│   ├── FaqService.java           Quản lý soạn câu hỏi thường gặp
│   ├── MediaRules.java           Loại file nào, nặng tối đa bao nhiêu, nội dung thật có đúng loại không
│   ├── SeenService.java          Đã xem tới tin nào
│   ├── TransferService.java      Chuyển khách sang người khác, phòng khác
│   ├── RatingService.java        Chấm sao
│   ├── NoteService.java          Lời nhắn khi không có ai trực
│   ├── ManagerService.java       Việc của quản lý: thêm, sửa, khóa nhân viên, đặt lại mật khẩu, xem và giao lại cuộc chat
│   ├── RecordService.java        Tìm và mở lại cuộc chat đã kết thúc
│   ├── ReportService.java        Báo cáo: đếm và tính trung bình từ bảng sessions
│   ├── AuditService.java         Nhật ký: quản lý nào đã làm gì, lúc nào
│   ├── DepartmentService.java    Thêm, đổi tên, ẩn phòng ban
│   ├── HoursService.java         Bây giờ có trong giờ làm việc không
│   ├── TemplateService.java      Câu trả lời mẫu
│   ├── BlockService.java         Chặn, bỏ chặn khách spam
│   ├── ShiftService.java         Ca trực: tạm nghỉ, nhận khách lại
│   ├── MonitorService.java       Mỗi giây chụp số liệu mạng, gửi cho quản lý đang xem
│   ├── NotifyService.java        Đẩy tin xuống trình duyệt của đúng người
│   ├── ViewService.java          Chọn dữ liệu mỗi người được thấy
│   └── RestoreService.java       Bật lại server thì xếp lại hàng đợi như cũ
│
├── models/                       GIỮ VÀ LƯU DỮ LIỆU
│   ├── Database.java             Đọc, ghi data/db.json, giữ ổ khóa chung
│   ├── AgentModel.java           Nhân viên, quản lý → bảng agents
│   ├── CustomerModel.java        Tài khoản khách    → bảng customers
│   ├── DepartmentModel.java      Phòng ban          → bảng departments
│   ├── SessionModel.java         Phiên chat         → bảng sessions
│   ├── NoteModel.java            Lời nhắn           → bảng notes
│   ├── RatingModel.java          Đánh giá           → bảng ratings
│   ├── MediaModel.java           Ảnh, video, ảnh đại diện → bảng media + thư mục data/uploads/
│   ├── AnnouncementModel.java    Thông báo cho nhân viên → bảng announcements
│   ├── FaqModel.java             Câu hỏi thường gặp cho bot → bảng faqs
│   ├── AuditModel.java           Nhật ký thao tác   → bảng audit (chỉ thêm và đọc)
│   ├── TemplateModel.java        Câu mẫu            → bảng templates
│   ├── SettingModel.java         Giờ làm việc       → bảng settings
│   ├── QueueModel.java           Hàng đợi, chỉ nằm trong RAM
│   └── OldFiles.java             Gom dữ liệu bản cũ (nhiều file) vào db.json, chỉ chạy một lần
│
├── entities/                     MỘT DÒNG DỮ LIỆU GỒM NHỮNG GÌ
│   ├── Agent.java                Nhân viên: tên, mật khẩu đã băm, vai trò, phòng
│   ├── Customer.java             Khách: tên, mật khẩu đã băm, đang ở phiên chat nào
│   ├── Session.java              Phiên chat: khách nào, ai phụ trách, các tin nhắn
│   ├── Department.java           Phòng ban: mã, tên, có đang ẩn không
│   ├── Template.java             Câu mẫu: tên ngắn, nội dung
│   ├── WorkHours.java            Giờ làm việc: ngày nào, từ mấy giờ tới mấy giờ
│   ├── Note.java                 Lời nhắn: tên, cách liên hệ, nội dung
│   ├── MediaFile.java            Một ảnh/video: thuộc phiên nào, loại gì, nặng bao nhiêu
│   ├── Announcement.java         Một thông báo: ai gửi, gửi cho ai, ai đã đọc
│   ├── Faq.java                  Một câu hỏi thường gặp: từ khóa, câu trả lời
│   ├── User.java                 Người đang kết nối là ai (như req.user)
│   ├── Role.java                 3 vai trò: khách, nhân viên, quản lý
│   ├── SessionStatus.java        Đang chờ, đang chat, đã xong
│   └── EndReason.java            Vì sao kết thúc: xong, bỏ đi, để lại lời nhắn, im lặng quá lâu
│
├── jobs/                         TỰ CHẠY MỖI GIÂY (như setInterval)
│   ├── Jobs.java                 Đồng hồ gọi ba việc bên dưới
│   ├── AgentTimeoutJob.java      Nhân viên rớt mạng quá 30 giây: trả khách về hàng
│   ├── CustomerTimeoutJob.java   Khách chờ mà vắng quá 3 phút: loại khỏi hàng
│   ├── MonitorJob.java           Đồng hồ riêng cho giám sát mạng, không chờ ổ khóa chung
│   ├── ReplyReminderJob.java     Khách chờ trả lời quá 3 phút: nhắc nhân viên; quá 10 phút: báo quản lý
│   └── IdleChatJob.java          Cuộc chat im lặng quá 15 phút: tự đóng
│
├── configs/
│   └── Config.java               Mọi con số chỉnh được
│
├── constants/
│   ├── Errors.java               Mọi câu báo lỗi
│   ├── AppError.java             Lỗi báo cho người dùng: throw new AppError(...)
│   ├── Reactions.java            Sáu cảm xúc được phép thả
│   ├── HttpStatus.java           Mã trạng thái HTTP (404, 413...) khi tải file
│   └── Limits.java               Tên, tin nhắn dài tối đa bao nhiêu
│
├── utils/
│   ├── PasswordUtil.java         Băm mật khẩu (như bcrypt)
│   ├── TokenUtil.java            Sinh token ngẫu nhiên
│   ├── Json.java                 JSON.parse, JSON.stringify tự viết
│   ├── JsonFile.java             Đọc, ghi file JSON
│   ├── TextUtil.java             Bỏ dấu tiếng Việt để tìm kiếm
│   ├── DateUtil.java             Đổi giữa mốc thời gian và ngày
│   ├── Log.java                  In log
│   └── StartupBanner.java        In địa chỉ web lúc bật server
│
├── express/                      "EXPRESS" TỰ VIẾT, ít khi phải mở
│   ├── Router.java               router.on("msg", ...)
│   ├── Request.java              req
│   ├── Response.java             res
│   ├── Middleware.java           Khuôn của một middleware
│   ├── Controller.java           Khuôn của một controller
│   ├── HttpRouter.java           app.post("/upload", ...) cho HTTP; không giữ khóa chung suốt yêu cầu
│   ├── HttpMiddleware.java       Khuôn middleware HTTP: trả về người gọi
│   └── HttpController.java       Khuôn controller HTTP
│
└── net/                          MẠNG TỰ VIẾT, phần lõi của môn học
    ├── WebServer.java            Mở cổng 8080, nhận kết nối TCP
    ├── HttpRequest.java          Đọc yêu cầu HTTP
    ├── HttpResponse.java         Trả lời HTTP
    ├── StaticFiles.java          Gửi file giao diện (như express.static)
    ├── HttpExchange.java         Một yêu cầu HTTP của app: đọc phần thân có giới hạn, gửi file theo khúc
    ├── HttpHandler.java          Chỗ nối: app nhận /upload, /files/; còn lại trả file giao diện
    ├── WebSocketHandshake.java   Bắt tay, đổi từ HTTP sang WebSocket
    ├── NetStats.java             Số liệu cả server: kết nối, frame, byte
    ├── ConnectionStats.java      Số liệu một kết nối, đo RTT
    ├── FrameRecord.java          Một dòng nhật ký frame
    ├── WebSocketConnection.java  Một kết nối đang mở: đọc và gửi tin
    └── WebSocketFrame.java       Đóng gói một tin để gửi đi
```

## Những cặp dễ nhầm

| Cặp | Khác nhau |
|---|---|
| `routes` và `express` | `routes` là danh sách lệnh của mình. `express` là bộ máy chạy danh sách đó, giống thư viện Express |
| `controllers` và `services` | Controller làm sạch dữ liệu (tên có trống không, dài quá không). Service quyết định nghiệp vụ (tên đã có ai dùng chưa) |
| `Agent` và `Customer` | Hai bảng tài khoản riêng, chung một form đăng nhập. Tên không trùng nhau; server tìm tài khoản ở bảng nào thì cấp quyền của bảng đó |
| `entities` và `models` | Entity là tờ hồ sơ. Model là cái tủ đựng hồ sơ |
| `configs` và `constants` | Config là con số hay chỉnh. Constants là câu chữ và giới hạn cố định |
| `NotifyService` và `ViewService` | View chọn dữ liệu được xem. Notify gửi dữ liệu đó đi |

## Ví dụ: Lan bấm "Bắt đầu chat"

| Bước | Ở đâu | Chuyện gì xảy ra |
|---|---|---|
| 1 | `net/` | Nhận tin `customer_join` từ trình duyệt của Lan |
| 2 | `express/` + `routes/CustomerRoutes` | Tìm thấy lệnh này thuộc `CustomerController.join` |
| 3 | `middlewares/Auth` | Lan đã đăng nhập bằng tài khoản khách, cho qua |
| 4 | `controllers/CustomerController` | Lấy vấn đề, phòng ban từ `req`, nhờ `Input` làm sạch |
| 5 | `services/CustomerService` | Lan có cuộc chat nào chưa xong ở phòng này không? Không thì tạo phiên mới |
| 6 | `models/SessionModel`, `QueueModel` | Lưu phiên, thêm Lan vào cuối hàng |
| 7 | `services/QueueService` | Phòng đó có nhân viên rảnh thì giao Lan luôn |
| 8 | `services/NotifyService` | Lan thấy "Sắp tới lượt bạn rồi", nhân viên thấy khách mới |

Muốn xem đường đi của các chức năng khác và cú pháp Java so với JS: [luongDi.md](luongDi.md).
