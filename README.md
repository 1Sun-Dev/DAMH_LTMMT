# Hệ thống chat hỗ trợ khách hàng trực tuyến

Đồ án môn **Lập trình mạng máy tính**: viết bằng Java thuần (tương thích JDK 11, chỉ dùng thư viện chuẩn).
Tầng mạng được tự cài đặt bằng `ServerSocket`/`Socket` và đa luồng: phục vụ file tĩnh qua HTTP,
bắt tay WebSocket và đọc/ghi frame theo RFC 6455. Không dùng framework, không dùng database.

## 1. Cách chạy

Yêu cầu: JDK 11 trở lên (`java -version`, `javac -version`).

```bash
./run.sh            # Linux / macOS, cổng mặc định 8080
./run.sh 9090       # đổi cổng
```

```bat
run.bat             :: Windows
run.bat 9090
```

Lệnh trên vừa biên dịch vừa chạy. Tham số đầy đủ:
`java -cp out chat.Main [cổng] [--data thư_mục_dữ_liệu] [--web thư_mục_giao_diện]`

| Trang | Địa chỉ |
|---|---|
| Khách hàng | http://localhost:8080/ |
| Nhân viên | http://localhost:8080/agent.html |

**Tài khoản demo** (tạo tự động trong `data/agents.json` ở lần chạy đầu, mật khẩu được băm PBKDF2):

| Tên đăng nhập | Mật khẩu | Họ tên |
|---|---|---|
| `nv1` | `matkhau1` | Nguyễn Văn An |
| `nv2` | `matkhau2` | Trần Thị Bình |

Muốn xoá sạch dữ liệu demo: tắt server rồi xoá thư mục `data/` (tài khoản demo sẽ được tạo lại).

### Chạy kiểm thử

```bash
./test.sh                  # Windows: test.bat
./test.sh -Dverbose=true   # kèm log server
```

Test tự khởi động một server riêng (cổng ngẫu nhiên, thư mục dữ liệu tạm), nên không đụng tới `data/`.

## 2. Chạy trên 2 máy vật lý (bắt buộc khi demo)

Mô hình: **Máy A** chạy server (đồng thời có thể mở trang nhân viên); **Máy B** (laptop hoặc điện thoại khác) chỉ cần
trình duyệt, không cần cài Java. Server lắng nghe trên `0.0.0.0`, nên nhận kết nối từ mọi card mạng.

**Bước 1 – Máy A:** chạy `./run.sh` (hoặc `run.bat`). Console in đúng địa chỉ dành cho máy khác, đã loại sẵn card ảo:

```
  Máy khác trong LAN:
     Khách hàng : http://192.168.1.62:8080/
     Nhân viên  : http://192.168.1.62:8080/agent.html   (wlp0s20f3)
  (card ảo, máy khác KHÔNG dùng được: 172.18.0.1   (br-e70c2ee467ba))
```

**Bước 2 – Máy B:** nối **cùng mạng Wi-Fi** với máy A, mở trình duyệt vào địa chỉ trên.

**Bước 3 – Phân vai gợi ý:**

| Máy A (server) | Máy B |
|---|---|
| `http://localhost:8080/agent.html`, đăng nhập `nv1` | `http://<IP-A>:8080/`, vào làm khách |
| Cửa sổ ẩn danh: `agent.html`, đăng nhập `nv2` | Điện thoại hoặc tab ẩn danh: thêm 1–2 khách |

Log trên máy A hiện IP của máy B (ví dụ `BẮT TAY thành công với /192.168.1.75:51234`), và đây là bằng chứng kết nối
đến từ máy vật lý khác. Để minh hoạ phần mất kết nối: **tắt Wi-Fi trên máy B** khoảng 10 giây rồi bật lại. Trang khách
báo "Mất kết nối – đang thử lại…", sau đó tự vào lại phiên với đủ lịch sử.

**Nếu máy B không vào được** (trình duyệt quay mãi hoặc báo hết thời gian):

1. Kiểm tra hai máy cùng mạng: IP phải cùng dải, ví dụ cùng `192.168.1.x`. Trên máy B chạy `ping <IP-A>`.
2. Mở tường lửa trên máy A:
   - Windows: lần đầu chạy, Windows hỏi quyền cho `java`, hãy tích **Private networks** rồi bấm **Allow**. Nếu lỡ chặn:
     mở PowerShell bằng quyền Admin và chạy
     `New-NetFirewallRule -DisplayName "Chat 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow`.
     Đồng thời đặt mạng Wi-Fi ở chế độ **Private** (Settings → Network → Wi-Fi → Network profile).
   - Linux: `sudo ufw allow 8080/tcp` (nếu dùng ufw) hoặc `sudo firewall-cmd --add-port=8080/tcp` (firewalld).
   - macOS: System Settings → Network → Firewall → cho phép `java` nhận kết nối đến.
3. VPN (Cloudflare WARP, công ty...) có thể chặn LAN. Với WARP, dải `192.168.0.0/16` mặc định được loại khỏi đường hầm
   nên không ảnh hưởng; nếu vẫn lỗi, tắt VPN khi demo.
4. Wi-Fi của trường, quán cà phê hoặc Wi-Fi khách thường bật **cách ly client** nên các máy không thấy nhau. Cách chắc chắn
   nhất là **phát hotspot từ điện thoại** rồi cho cả hai máy kết nối vào; IP của máy A có thể đổi, nên hãy xem lại console.
5. Cổng 8080 bị chiếm: chạy `./run.sh 9090` và dùng cổng 9090 trên máy B.

Ứng dụng không cần Internet: không dùng CDN, mọi file đều nằm trong `web/`.

## 3. Kiến trúc

```
 Trình duyệt khách / nhân viên                     SERVER (1 tiến trình Java, 1 cổng 8080)
 ┌──────────────────────────┐        TCP      ┌────────────────────────────────────────────────┐
 │ index.html / agent.html  │ ─── HTTP GET ──▶│ luồng "accept": ServerSocket.accept()           │
 │ customer.js / agent.js   │                 │      │ mỗi kết nối -> 1 luồng trong thread pool │
 │ common.js (ChatSocket)   │                 │      ▼                                          │
 │   tự kết nối lại,        │                 │ net/WebServer.handle(): đọc header HTTP         │
 │   outbox + cid,          │                 │   ├─ không phải Upgrade -> StaticFiles (web/)   │
 │   heartbeat ứng dụng     │ ── Upgrade ────▶│   └─ Upgrade -> WebSocketHandshake, trả 101     │
 └──────────────────────────┘                 │              │                                  │
            ▲   frame WebSocket (JSON)        │              ▼                                  │
            └────────────────────────────────▶│ WebSocketConnection                             │
                                              │   luồng ĐỌC : giải mã frame -> onText()          │
                                              │   luồng GHI : hàng đợi gửi -> socket             │
                                              │              │                                  │
                                              │              ▼                                  │
                                              │ handler/MessageRouter: xem "type" -> gọi service│
                                              │   service/* + security/AccessControl            │
                                              │   (chung MỘT khoá: ChatState)   │ chụp JSON     │
                                              │              ▼                                  │
                                              │ Store (luồng "luu-file") -> data/*.json, *.log   │
                                              │ luồng "heartbeat": ping 10s, ngắt nếu 30s im     │
                                              │ luồng "kiem-tra-nv": NV offline > 30s -> requeue │
                                              └────────────────────────────────────────────────┘
```

### Các luồng (thread) trong server

| Luồng | Số lượng | Nhiệm vụ |
|---|---|---|
| `accept` | 1 | Chặn ở `accept()`, nhận kết nối TCP mới rồi giao cho pool |
| `conn-N` | 1 cho mỗi kết nối | Đọc header HTTP; nếu là WebSocket thì làm luồng **đọc** frame |
| `ws-ghi-N` | 1 cho mỗi WebSocket | Lấy frame từ **hàng đợi gửi riêng** rồi ghi ra socket |
| `heartbeat` | 1 | Cứ 10 s gửi PING; kết nối nào im lặng quá 30 s thì bị ngắt |
| `kiem-tra-nv` | 1 | Mỗi giây kiểm tra nhân viên mất kết nối quá 30 s |
| `luu-file` | 1 | Ghi file phiên/đánh giá theo đúng thứ tự, không giữ khoá |

**Vì sao client chậm không làm treo client khác?** Khi server gửi tin cho ai đó, nó chỉ `offer()` frame vào
`LinkedBlockingQueue` của kết nối đó, nên không bao giờ bị chặn. Nếu mạng của client chậm, chỉ luồng `ws-ghi` của
chính client đó bị chặn ở `write()`. Hàng đợi đầy (1000 frame) nghĩa là client không đọc kịp, và server sẽ ngắt client đó.

**An toàn luồng.** Mọi trạng thái dùng chung (phiên, hàng đợi, nhân viên) nằm trong `ChatState` và chỉ được truy cập
trong `synchronized (state)`. Mọi service dùng chung đúng một khoá này, không tạo khoá riêng. Trong khoá chỉ làm việc nhanh: gửi tin là đẩy vào hàng đợi, còn ghi file thì giao cho luồng
`luu-file`. Việc chậm duy nhất là băm PBKDF2 khi đăng nhập (khoảng 50–100 ms), nên được làm **ngoài khoá**.
Các biến đọc từ nhiều luồng ngoài khoá (`lastSeen`, `attachment`) được khai báo `volatile`; bộ đếm dùng `AtomicLong`/`AtomicBoolean`.

## 4. Giao thức tin nhắn

Kết nối: `ws://<host>:<cổng>/ws`. Mỗi frame text là một đối tượng JSON có trường `type`.

### Client → Server

| type | Ai gửi | Trường | Ý nghĩa |
|---|---|---|---|
| `customer_join` | Khách | `name` (≤50), `issue` (≤300) | Tạo phiên mới, vào cuối hàng đợi |
| `agent_login` | Nhân viên | `username`, `password` | Đăng nhập |
| `resume` | Cả hai | `token` | Kết nối lại bằng session token, nhận lại toàn bộ trạng thái |
| `msg` | Cả hai | `text` (≤2000), `cid`; nhân viên thêm `sessionId` | Gửi tin. `cid` là mã do client sinh để chống trùng |
| `typing` | Cả hai | `typing` (bool); nhân viên thêm `sessionId` | Báo "đang gõ" |
| `end_session` | Cả hai | nhân viên thêm `sessionId` | Kết thúc phiên (khách đang chờ thì rời hàng đợi) |
| `rate` | Khách | `stars` (1–5), `comment` | Đánh giá, chỉ sau khi phiên kết thúc, mỗi phiên một lần |
| `transfer` | Nhân viên | `sessionId`, `to` (username) | Chuyển khách cho nhân viên khác |
| `logout` | Nhân viên | — | Đăng xuất; khách của nhân viên được đưa lên đầu hàng đợi |
| `leave` | Khách | — | Thoát: kết thúc phiên và thu hồi token |
| `ping` | Cả hai | — | Heartbeat ứng dụng, server trả `pong` |

### Server → Client

| type | Gửi cho | Trường chính | Ý nghĩa |
|---|---|---|---|
| `joined` | Khách | `token`, `session` | Tạo phiên thành công |
| `state` | Khách | `session` {status, position, agentName, agentOnline, rating, messages[]} | Trạng thái đầy đủ khi kết nối lại |
| `status` | Khách | `status` (waiting/active/ended), `position`, `agentName`, `agentOnline` | Trạng thái thay đổi, vị trí trong hàng đợi |
| `login_ok` | Nhân viên | `token`, `name`, `maxSessions`, `sessions[]` | Đăng nhập/kết nối lại thành công, kèm các phiên đang mở |
| `login_error` | Nhân viên | `message` | Sai tài khoản/mật khẩu (sai 5 lần thì bị ngắt) |
| `resume_failed` | Cả hai | — | Token không hợp lệ hoặc hết hạn |
| `session_start` | Nhân viên | `session` {id, customerName, issue, customerOnline, messages[]} | Được phân/chuyển một khách mới |
| `session_removed` | Nhân viên | `sessionId`, `reason` | Phiên đã được chuyển đi |
| `session_ended` | Nhân viên | `sessionId`, `by` | Phiên kết thúc |
| `message` | Hai phía của phiên | `sessionId`, `message` {id, from, name, text, ts, cid} | Tin mới. `from` = customer/agent/system |
| `typing` | Phía bên kia | `typing`, (`sessionId`) | Đang gõ |
| `presence` | Phía bên kia | `online`, (`sessionId`) | Bên kia online/offline |
| `queue` | Mọi nhân viên | `items[]` {sessionId, name, issue, since} | Danh sách hàng đợi |
| `agents` | Mọi nhân viên | `agents[]` {username, name, online, load} | Trạng thái nhân viên |
| `rated` | Khách | `stars` | Đã ghi nhận đánh giá |
| `left` | Khách | — | Đã thoát, token không còn dùng được |
| `rate_limited` | Người gửi | `message` | Gửi quá nhanh, tin bị từ chối (client tự gửi lại) |
| `logged_out` | Nhân viên | — | Đã đăng xuất |
| `error` | Người gửi | `message` | Lỗi: JSON hỏng, thiếu quyền, tin quá dài... |
| `pong` | Người gửi | — | Trả lời `ping` |

### Không mất, không trùng tin khi kết nối lại

1. Mỗi tin có `id` tăng dần theo phiên (do server cấp) và `cid` do client cấp.
2. Tin client gửi được giữ trong **outbox** (localStorage/sessionStorage) cho tới khi server gửi lại tin có cùng `cid`.
3. Khi kết nối lại, client gửi `resume`. Server trả **toàn bộ lịch sử**, client vẽ lại từ đầu, bỏ khỏi outbox các tin đã có
   `cid` trong lịch sử, rồi gửi lại những tin còn lại.
4. Server bỏ qua tin có `cid` đã gặp, nên một tin gửi lại hai lần cũng chỉ được lưu một lần. Phía client cũng bỏ qua tin có `id` đã vẽ.

## 5. Chi tiết tầng mạng (RFC 6455)

- **Bắt tay** (`WebSocketHandshake`): kiểm tra `GET /ws`, `Upgrade: websocket`, `Connection: Upgrade`,
  `Sec-WebSocket-Version: 13` (sai thì trả 426), key base64 dài 16 byte.
  Trả `101 Switching Protocols` với `Sec-WebSocket-Accept = base64(SHA-1(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))`.
- **Giải mã frame** (`WebSocketConnection.readLoop`): FIN/RSV/opcode; độ dài 7 bit, 16 bit (126) hoặc 64 bit (127);
  frame từ client **bắt buộc có mask**, payload được XOR với `key[i % 4]`.
- **Phân mảnh**: frame đầu có FIN=0, sau đó là các frame continuation (opcode 0) cho tới khi FIN=1. Control frame (ping)
  được phép chen giữa các mảnh.
- **Ping/Pong/Close**: nhận PING thì trả PONG cùng payload; nhận CLOSE thì đáp CLOSE cùng mã rồi đóng.
  Server tự ping mỗi 10 s; kết nối im lặng quá 30 s bị coi là chết. Trình duyệt không nhìn thấy ping ở tầng frame,
  nên client còn gửi `{"type":"ping"}` ở tầng ứng dụng để tự phát hiện mất mạng.
- **Giới hạn và mã đóng**: frame hoặc message > 64 KB → 1009 (kiểm tra *trước khi* cấp phát bộ nhớ); thiếu mask,
  RSV ≠ 0 hoặc control frame sai → 1002; UTF-8 sai → 1007; frame nhị phân → 1003; header HTTP > 8 KB thì bị từ chối;
  tối đa 500 kết nối đồng thời.

## 6. Bảo mật cơ bản

| Nội dung | Cách làm |
|---|---|
| Mật khẩu | PBKDF2-HMAC-SHA256, 120 000 vòng, salt 16 byte ngẫu nhiên; so sánh bằng `MessageDigest.isEqual` (thời gian hằng số) |
| Session token | 192 bit từ `SecureRandom`; token nhân viên chỉ nằm trong RAM |
| XSS | Mọi nội dung hiển thị đều gán bằng `textContent`; thêm header CSP `default-src 'self'` |
| Path traversal | Giải mã URL, `normalize()`, kiểm tra `startsWith(webRoot)` và `toRealPath()` (chặn cả symlink) |
| Giới hạn | Tin ≤ 2000 ký tự, tên ≤ 50, vấn đề ≤ 300, JSON lồng ≤ 32 cấp, frame ≤ 64 KB |
| Phân quyền | Server gắn danh tính vào kết nối. Lệnh của nhân viên kiểm tra role; nhân viên chỉ gửi/kết thúc/chuyển được phiên **ACTIVE do chính mình phụ trách**; khách chỉ thao tác trên phiên của mình (server bỏ qua `sessionId` khách gửi lên) |
| Dò mật khẩu | Sai 5 lần (cùng tài khoản + IP) thì chờ 5 phút, nối lại cũng vậy; username không tồn tại vẫn băm một lần để thời gian phản hồi như nhau |
| Token khách | Hết hạn sau 24 giờ không hoạt động; bấm Thoát thì thu hồi ngay |
| Chống spam | 5 tin/giây, dồn tối đa 20; cố gửi tiếp thì bị ngắt |
| Log | Không in mật khẩu, token hay nội dung tin nhắn; chỉ in loại tin, phân công, kết nối/ngắt |

Chi tiết từng lỗi đã sửa nằm trong `docs/security/`, mỗi lỗi một file.

## 7. Tổ chức source code

Mỗi file một chức năng. Một tin nhắn đi theo đường:
`net` → `handler` → `service` (hỏi quyền ở `security`) → `store`, dữ liệu trong RAM nằm ở `model`.

```
src/chat/
  Main.java       đọc tham số dòng lệnh, khởi động
  ChatApp.java    nối các phần lại; chứa bảng "type nào -> service nào"
  net/            mạng: TCP, HTTP, WebSocket
  handler/        nhận JSON, chuyển tới đúng service
  security/       quyền, mật khẩu, token
  service/        nghiệp vụ, mỗi chức năng một file
  model/          dữ liệu trong RAM
  store/          đọc/ghi file trong data/
  util/           JSON, log, tiện ích
```

| File | Chức năng |
|---|---|
| `net/WebServer` | `ServerSocket` trên 0.0.0.0, luồng accept + thread pool, heartbeat |
| `net/HttpRequest`, `HttpResponse` | Đọc/phân tích header HTTP; ghi phản hồi ngắn |
| `net/StaticFiles` | Phục vụ file trong `web/`, chặn path traversal |
| `net/WebSocketHandshake` | Bắt tay nâng cấp lên WebSocket |
| `net/WebSocketConnection` | Một kết nối: luồng đọc giải mã frame, hàng đợi gửi + luồng ghi riêng |
| `net/WebSocketFrame` | Opcode và đóng gói frame gửi đi |
| `handler/MessageRouter` | Đọc JSON, xem `type`, gọi service tương ứng |
| `security/AccessControl` | Kết nối này là ai, có được đụng vào phiên này không |
| `security/CustomerTokens` | Hạn dùng và thu hồi token khách |
| `security/LoginGuard` | Chống dò mật khẩu |
| `security/RateLimiter` | Giới hạn tốc độ gửi tin |
| `security/SecurityConfig` | Các con số bảo mật |
| `security/PasswordUtil`, `TokenUtil` | Băm/kiểm tra mật khẩu PBKDF2; sinh token ngẫu nhiên |
| `service/JoinService` | Khách tạo phiên, vào hàng đợi (`customer_join`) |
| `service/LoginService` | Nhân viên đăng nhập, đăng xuất (`agent_login`, `logout`) |
| `service/ResumeService` | Kết nối lại bằng token (`resume`) |
| `service/MessageService` | Gửi tin, chống trùng (`msg`) |
| `service/TypingService` | Đang gõ (`typing`) |
| `service/TransferService` | Chuyển khách (`transfer`) |
| `service/EndSessionService` | Kết thúc phiên (`end_session`) |
| `service/LeaveService` | Khách bấm Thoát (`leave`) |
| `service/RatingService` | Đánh giá (`rate`) |
| `service/Assignment` | Hàng đợi và phân công (ít phiên nhất, tối đa 3); trả khách về đầu hàng đợi |
| `service/AgentConnector` | Gắn kết nối vào nhân viên, dùng chung cho đăng nhập và kết nối lại |
| `service/DisconnectService` | Kết nối bị ngắt: đánh dấu offline, báo phía bên kia |
| `service/AgentTimeoutChecker` | Mỗi giây tìm nhân viên mất kết nối quá hạn |
| `service/Notifier`, `Views` | Gửi sự kiện tới đúng người; dựng dữ liệu JSON cho mỗi bên |
| `service/StateLoader` | Nạp lại dữ liệu từ đĩa khi khởi động |
| `model/ChatState` | Dữ liệu dùng chung, đồng thời là khoá duy nhất |
| `model/Agent`, `Session`, `SessionStatus`, `Identity` | Nhân viên, phiên chat, trạng thái phiên, danh tính của kết nối |
| `store/Store` | Cửa vào tầng lưu trữ |
| `store/AgentStore`, `SessionStore`, `RatingStore` | `agents.json`; `sessions/<id>.json` (ghi file tạm rồi đổi tên); `ratings.log` |
| `store/FileWriterThread` | Luồng ghi file duy nhất, giữ đúng thứ tự |
| `util/Json`, `Log`, `TextUtil`, `StartupBanner` | Đọc/ghi JSON; log; kiểm tra chuỗi nhập; in địa chỉ LAN |
| `web/common.js` | `ChatSocket`: tự kết nối lại (0.5 s → 5 s), heartbeat ứng dụng; hàm vẽ tin bằng `textContent` |
| `web/customer.js` | Màn hình khách: tham gia, vị trí hàng đợi, chat, outbox, kết thúc, chấm sao |
| `web/agent.js` | Màn hình nhân viên: đăng nhập, danh sách phiên, hàng đợi, chuyển, kết thúc |
| `test/chat/ChatTest` | Kiểm thử tích hợp bằng `java.net.http.WebSocket` và socket thô |

**Thêm một chức năng mới:** tạo một file trong `service/`, rồi thêm một dòng `.on("type", ...)` trong `ChatApp`.

### Quy tắc phân công

- Khách mới vào **cuối** hàng đợi. Mỗi khi có thay đổi (khách mới, nhân viên online, phiên kết thúc, chuyển phiên),
  server lấy khách **đầu** hàng đợi giao cho nhân viên **online** đang có **ít phiên nhất** (tối đa 3).
- Nhân viên mất kết nối: các phiên được giữ nguyên trong 30 s; khách thấy "nhân viên tạm offline".
  Quá 30 s thì các khách đó được đưa lên **đầu** hàng đợi (giữ thứ tự) và phân lại.
- Sau khi server khởi động lại: phiên đang chat chờ nhân viên cũ đăng nhập lại trong 30 s, quá hạn thì lên đầu hàng đợi;
  khách dùng token cũ để vào lại phiên. Nhân viên phải đăng nhập lại vì token nhân viên không lưu ra đĩa.

## 8. Kịch bản demo gợi ý (2 máy, khoảng 5 phút)

1. Máy A: `./run.sh`, chỉ cho giảng viên log khởi động và địa chỉ LAN.
2. Máy A: `agent.html`, đăng nhập `nv1`; cửa sổ ẩn danh đăng nhập `nv2`.
3. Máy B (và điện thoại nếu có): mở `http://<IP-A>:8080/`, vào làm khách. Trên log máy A, chỉ dòng
   `BẮT TAY ... /<IP-máy-B>` và dòng `PHÂN CÔNG`.
4. Chat hai chiều giữa máy A và máy B; chỉ "đang gõ", giờ gửi và số tin chưa đọc trên tab nhân viên.
5. Chuyển khách từ nv1 sang nv2.
6. Tắt Wi-Fi máy B 10 giây rồi bật lại: khách tự kết nối lại, lịch sử còn nguyên. (Hoặc `Ctrl+C` server rồi chạy lại.)
7. Kết thúc phiên, chấm sao trên máy B, mở `data/ratings.log` trên máy A.
8. `./test.sh`: 10 test tự động.

## 9. Hướng phát triển

- Gửi file/ảnh trong khung chat.
- Chatbot trả lời tự động khi chưa có nhân viên.
- Mã hoá TLS (HTTPS/WSS).
- Lưu trữ bằng cơ sở dữ liệu thay cho file JSON; tìm kiếm lịch sử, báo cáo thống kê.
- Trang quản trị tạo/xoá tài khoản nhân viên, đổi mật khẩu.
- Dùng NIO/`Selector` hoặc virtual thread (JDK 21) để phục vụ hàng chục nghìn kết nối.
- Kiểm tra header `Origin`.
