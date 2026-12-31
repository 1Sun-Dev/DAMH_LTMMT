# Đọc code server thế nào

Server viết bằng Java nhưng xếp thư mục giống ScholarGo. Biết Express là lần được.

| Thư mục | Việc | Bên ScholarGo |
|---|---|---|
| `Main`, `ChatApp` | Đọc tham số, dựng server | `server.js`, `app.js` |
| `routes/` | Lệnh nào, ai được gọi, vào hàm nào | `routes/` |
| `middlewares/` | Kiểm tra vai trò, chống gửi quá nhanh | `middlewares/` |
| `controllers/` | Đọc và làm sạch `req`, gọi service, trả `res` | `controllers/` |
| `services/` | Nghiệp vụ | `services/` |
| `models/` | Tìm, thêm, lưu dữ liệu (RAM + `data/db.json`) | `models/` |
| `entities/` | Một dòng dữ liệu có những cột nào | bảng trong database |
| `jobs/` | Việc chạy mỗi giây | `jobs/` |
| `configs/`, `constants/`, `utils/` | Con số chỉnh được, câu báo lỗi, hàm phụ | như tên |
| `express/` | `req`, `res`, `router.on(...)` tự viết | thư viện `express` |
| `net/` | TCP, HTTP, WebSocket tự viết | thư viện `http`, `ws` |

`net/` là phần lõi của môn Lập trình mạng. Muốn hiểu chức năng thì chưa cần mở nó.

## Mẹo: tìm một chức năng

Mở `routes/`, tìm tên lệnh, rồi đi theo từng hàm. Ví dụ khách bấm **Gửi**:

```
Trình duyệt gửi {type: "msg", text: "xin chào"}
  → express/Router.onText            đọc JSON, tìm route tên "msg"
  → routes/ChatRoutes                router.on("msg", Auth::chatMember, ChatController::sendMessage)
  → middlewares/Auth.chatMember      có phải khách hoặc nhân viên không?
  → controllers/ChatController       lấy text, cid từ req, Input kiểm tra độ dài
  → services/ChatService.sendMessage phiên còn mở không, chống trùng, thêm tin
      → models/SessionModel.save     hẹn ghi db.json
      → services/NotifyService       gửi tin cho khách và nhân viên
```

## Luồng của từng chức năng

| Người dùng làm gì | Lệnh | Controller | Service chính |
|---|---|---|---|
| Đăng nhập (khách, nhân viên, quản lý) | `login` | `AuthController.login` | `AuthService.login` → trả `signed_in` gồm vai trò và token |
| Khách đăng ký | `register` | `AuthController.register` | `AuthService.register` → trả `signed_in` |
| Khách xem cột phòng ban | `departments` | `CustomerController.departments` | `ViewService.departments` |
| Khách chọn phòng, xem lại tin cũ | `history` | `CustomerController.history` | `HistoryService.find` → `ViewService.history` |
| Khách gửi tin đầu tiên của phiên mới | `customer_join` | `CustomerController.join` | `CustomerService.join` → `QueueService.assignWaiting` |
| Vào trang chat sau khi đăng nhập, mở lại trang, có mạng lại | `resume` | `AuthController.resume` | `AuthService.resume` → `ConnectionService.connectAgent` / `connectCustomer` |
| Gửi tin | `msg` | `ChatController.sendMessage` | `ChatService.sendMessage` |
| Nhân viên xem tin cũ của khách đang tiếp | `customer_history` | `ChatController.customerHistory` | `SessionService.findForStaff` (có đang tiếp không) → `HistoryService.findForStaff` → `ViewService.historyForStaff` |
| Thả cảm xúc | `react` | `ChatController.react` | `MessageService.react` → `NotifyService.messageChanged` |
| Thu hồi tin | `recall` | `ChatController.recall` | `MessageService.recall` (quá 24 giờ thì từ chối; có file thì `MediaModel.remove`) → `NotifyService.messageChanged` |
| Quản lý gỡ tin vi phạm | `message_remove` | `ManagerController.removeMessage` | `ManagerService.removeMessage` → `MessageService.removeByManager` (dùng chung phần xoá với thu hồi, thêm `removedBy`) |
| Ghim, bỏ ghim tin | `pin` | `ChatController.pin` | `MessageService.pin` → `NotifyService.pinned` |
| Đọc tin (hiện "Đã xem") | `seen` | `ChatController.seen` | `SeenService.markSeen` → `NotifyService.agentSeen` / `customerSeen` |
| Nhân viên chọn khách đang chờ | `queue_pick` | `ChatController.pickWaiting` | `QueueService.pick` → `assignWaiting` |
| Chuyển khách | `transfer` | `ChatController.transfer` | `TransferService.toAgent` / `toDepartment` |
| Nhân viên tạm nghỉ, nhận khách lại | `set_paused` | `ShiftController.setPaused` | `ShiftService.setPaused` → `QueueService.assignWaiting` |
| Khách đổi phòng khi đang chat | không gửi lệnh đóng | — | Giao diện chỉ đổi phòng đang xem. Mỗi phòng một phiên, `SessionModel.findOpen` tìm mọi phiên đang mở |
| Khách bấm Thoát | `leave` | `CustomerController.leave` | `CustomerService.leave` |
| Kết thúc | `end_session` | `ChatController.end` | `SessionService.end` → `close` |
| Khách chấm sao | `rate` | `CustomerController.rate` | `RatingService.rate` |
| Khách để lại lời nhắn | `leave_note` | `NoteController.create` | `NoteService.create` |
| Quản lý thêm nhân viên | `agent_create` | `ManagerController.createAgent` | `ManagerService.createAgent` |
| Quản lý sửa nhân viên | `agent_update` | `ManagerController.updateAgent` | `ManagerService.updateAgent` → `ProfileService.tellOthers` (khách và đồng nghiệp thấy tên mới) |
| Quản lý đặt lại mật khẩu | `agent_reset_password` | `ManagerController.resetPassword` | `ManagerService.resetPassword` (băm ngoài khóa) → `kickOut`; người đó đổi mật khẩu xong thì `ProfileService.changePassword` cho nhận khách lại |
| Quản lý khóa nhân viên | `agent_set_disabled` | `ManagerController.setDisabled` | `ManagerService.setDisabled` |
| Quản lý chỉnh số khách tối đa | `agent_set_max` | `ManagerController.setMaxSessions` | `ManagerService.setMaxSessions` → `QueueService.assignWaiting` (có chỗ thì khách chờ vào luôn) |
| Quản lý mở xem cuộc chat | `chat_watch` | `ManagerController.watchChat` | `ManagerService.watchChat` → `NotifyService.chatView` |
| Quản lý thôi xem | `chat_unwatch` | `ManagerController.unwatchChat` | `ManagerService.unwatchChat` |
| Quản lý giao khách | `chat_assign` | `ManagerController.assignChat` | `ManagerService.assignChat` → `TransferService.toAgentByManager` |
| Quản lý nhắn riêng cho nhân viên | `chat_whisper` | `ManagerController.whisper` | `ManagerService.whisper` → `ChatService.addInternalMessage` → `NotifyService.internalMessage` (không gửi cho khách) |
| Quản lý gửi thông báo | `announce` | `AnnouncementController.send` | `AnnouncementService.send` (chốt người nhận) → `NotifyService.announcements` / `sentAnnouncements` |
| Nhân viên bấm "Đã đọc" | `announcement_read` | `AnnouncementController.markRead` | `AnnouncementService.markRead` |
| Bot trả lời khách đang chờ | (tự động sau `customer_join`, `msg` của khách) | — | `BotService.replyIfWaiting` → `FaqMatcher.best` → `ChatService.addBotMessage` |
| Quản lý soạn câu hỏi cho bot | `faq_save`, `faq_remove` | `SettingController.saveFaq` / `removeFaq` | `FaqService.save` / `remove` → `NotifyService.allFaqs` |
| Quản lý tiếp quản cuộc chat | `chat_take_over` | `ManagerController.takeOver` | `ManagerService.takeOver` → `TransferService.toManager`; sau đó quản lý nhắn qua `msg` như nhân viên |
| Tra cứu chat đã kết thúc | `chat_search`, `chat_record` | `ReportController.search` / `openRecord` | `RecordService.search` / `open` |
| Báo cáo | `report` | `ReportController.report` | `ReportService.create`: đi một vòng qua mọi phiên, cộng dồn vào dòng của ngày, phòng, nhân viên (thêm thời gian xử lý, số lần bị nhắc; quản lý tiếp quản có dòng riêng) |
| Xuất báo cáo ra Excel | (không gửi lệnh) | — | Giao diện: `helpers/reportToCsv` đổi báo cáo đang xem thành CSV, `utils/downloadText` tải về kèm BOM để Excel đọc đúng tiếng Việt |
| Nhật ký thao tác | `audit` | `ReportController.audit` | `AuditService.findLatest`. Ghi vào thì mỗi service tự gọi `AuditService.write` khi việc đã xong |
| Thêm, đổi tên, ẩn phòng ban | `department_create`, `department_rename`, `department_hide` | `SettingController` | `DepartmentService` → `NotifyService.departments` |
| Đặt giờ làm việc | `hours_save` | `SettingController.saveHours` | `HoursService.save`. Khách hỏi `departments` thì `HoursService.view` trả lời trong giờ hay ngoài giờ |
| Câu trả lời mẫu | `template_save`, `template_remove` | `SettingController` | `TemplateService` → `NotifyService.allTemplates` |
| Chặn, bỏ chặn khách | `customer_block`, `customer_unblock` | `SettingController` | `BlockService.block` → `CustomerService.signOut` (dùng chung với nút Thoát); lần sau đăng nhập thì `AuthService.enterAsCustomer` từ chối |
| Quản lý mở, đóng mục Mạng | `monitor_start`, `monitor_stop` | `MonitorController` | `MonitorService.start` / `stop`; `MonitorJob` gửi số liệu mỗi giây |
| Gửi ảnh, video (HTTP, không phải WebSocket) | `POST /upload` | `MediaController.upload` | `MediaService.upload`: kiểm tra (khóa) → nhận file vào file tạm (không khóa) → `MediaRules.checkContent` → `MediaModel.keep` → `ChatService.sendAttachment` |
| Khách chọn ảnh ở màn nhập vấn đề (chưa có phiên) | `customer_join` rồi `POST /upload` | `CustomerController.join`, rồi `MediaController.upload` | Giao diện (`customerChat.joinWithFile`) vào hàng đợi trước, nhận `joined` thì mới gửi file; server dùng lại hai luồng có sẵn |
| Sửa profile (tên, số điện thoại, email) | `profile_update` | `ProfileController.update` | `ProfileService.update` → `NotifyService.profileSaved`, `customerProfile` / `status` cho người làm việc cùng |
| Đổi mật khẩu | `password_change` | `ProfileController.changePassword` | `ProfileService.changePassword` (băm ngoài khóa) → token mới, `NotifyService.passwordChanged` |
| Đổi ảnh đại diện | `POST /avatar` | `MediaController.uploadAvatar` | `MediaService.uploadAvatar` → `ProfileService.setAvatar` (xóa ảnh cũ) |
| Bỏ ảnh đại diện | `avatar_remove` | `ProfileController.removeAvatar` | `ProfileService.removeAvatar` |
| Xem ảnh, video đã gửi | `GET /files/<mã>` | `MediaController.download` | `MediaService.open` (ai được xem) → `HttpExchange.sendFile` |

Gửi file đi theo đường HTTP riêng vì tin WebSocket tối đa 64 KB: `net/WebServer` → `net/HttpHandler` → `express/HttpRouter` → `routes/MediaRoutes` → `middlewares/TokenAuth` → `controllers/MediaController` → `services/MediaService` → `models/MediaModel`. Cùng thứ tự các tầng như WebSocket, chỉ khác là `HttpRouter` không giữ ổ khóa chung suốt yêu cầu (nhận video mất vài giây), service tự khóa ở đoạn ngắn đụng dữ liệu.

Ba việc không ai bấm, `jobs/` tự chạy mỗi giây:

- `AgentTimeoutJob`: nhân viên mất mạng quá 30 giây thì trả khách về đầu hàng đợi.
- `CustomerTimeoutJob`: khách đang chờ mà vắng quá 3 phút thì bị loại khỏi hàng.
- `ReplyReminderJob`: khách nhắn mà chưa được trả lời quá 3 phút thì nhắc nhân viên, quá 10 phút thì báo quản lý (`ReminderService`, mỗi tin chỉ nhắc một lần).
- `IdleChatJob`: cuộc chat không có tin mới quá 15 phút thì tự đóng, trả chỗ cho khách khác.

## Java đặt cạnh JS

| JS | Java trong project này |
|---|---|
| `const name = 'An'` | `String name = "An";` (ghi kiểu dữ liệu ở trước) |
| `const n = 5`, `const ok = true` | `int n = 5;`, `boolean ok = true;` |
| `a === b` với chuỗi | `a.equals(b)` (dùng `==` với chuỗi là sai) |
| `const list = []` | `List<String> list = new ArrayList<>();` |
| `list.push(x)`, `list[0]`, `list.length` | `list.add(x)`, `list.get(0)`, `list.size()` |
| `const map = {}` / `new Map()` | `Map<String, Agent> map = new HashMap<>();` |
| `map[key] = v`, `map[key]`, `key in map` | `map.put(key, v)`, `map.get(key)`, `map.containsKey(key)` |
| `for (const x of list)` | `for (String x : list)` |
| `throw new AppError(...)` | giống hệt |
| `(req, res) => ...` truyền vào hàm | `ChatController::sendMessage` |
| `export default new SavedService()` | hàm `static`, gọi thẳng `ChatService.sendMessage(...)` |
| hàm `#riêng` | `private static` |
| `function f() {}` không trả gì | `void f() {}` |

`synchronized (Database.LOCK) { ... }` thì JS không có. Node chỉ chạy một việc một lúc, còn Java chạy nhiều luồng cùng lúc,
nên hai khách có thể cùng giành một chỗ trống. Ổ khóa này bắt họ xếp hàng: người trước xong thì người sau mới được vào.

## Chỗ luyện LeetCode ngay trong project

| Dạng bài | Xem ở |
|---|---|
| HashMap tra cứu nhanh | `models/AgentModel` |
| Hàng đợi hai đầu (Deque) | `models/QueueModel` |
| HashSet chống trùng | `cids` trong `services/ChatService` |
| Duyệt tìm phần tử nhỏ nhất | `findFreeAgent`, `isFreer` trong `services/QueueService` |
| Đọc chuỗi từng ký tự, đệ quy | `utils/Json` |
| Phép toán bit | `net/WebSocketConnection` (khó, xem sau cùng) |
