# Hệ thống chat hỗ trợ khách hàng trực tuyến

Đồ án môn **Lập trình mạng máy tính**: server viết bằng Java thuần (tương thích JDK 11, chỉ dùng thư viện chuẩn),
giao diện viết bằng React và Tailwind CSS.
Tầng mạng được tự cài đặt bằng `ServerSocket`/`Socket` và đa luồng: phục vụ file tĩnh qua HTTP,
bắt tay WebSocket và đọc/ghi frame theo RFC 6455. Server không dùng framework, không dùng database.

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
`java -cp out Main [cổng] [--data thư_mục_dữ_liệu] [--web thư_mục_giao_diện] [--test]`

`--test` tắt phần bắt chờ 5 phút khi sai mật khẩu nhiều lần, chỉ dùng lúc tự thử: `run.bat --test`. Demo hay chạy thật thì không dùng.

| Trang | Địa chỉ |
|---|---|
| Giới thiệu, chọn phòng | http://localhost:8080/ |
| Đăng nhập (mọi vai trò), khách đăng ký | http://localhost:8080/login |
| Khách hàng chat | http://localhost:8080/chat |
| Nhân viên, quản lý | http://localhost:8080/agent |

**Tài khoản demo** (tạo tự động trong `data/agents.json` ở lần chạy đầu, mật khẩu được băm PBKDF2):

| Tên đăng nhập | Mật khẩu | Họ tên | Vai trò |
|---|---|---|---|
| `nv1` | `matkhau1` | Nguyễn Văn An | Nhân viên Tư vấn |
| `nv2` | `matkhau2` | Trần Thị Bình | Nhân viên Tư vấn |
| `nv3` | `matkhau3` | Lê Minh Châu | Nhân viên Kỹ thuật |
| `nv4` | `matkhau4` | Phạm Quốc Dũng | Nhân viên Thanh toán |
| `nv5` | `matkhau5` | Hoàng Thu Hà | Nhân viên Bảo hành |
| `nv6` | `matkhau6` | Vũ Đức Khang | Nhân viên Khiếu nại |
| `ql1` | `matkhauql1` | Đỗ Mai Lan | Quản lý |

**Tài khoản khách demo** (cũng đăng nhập ở `/login`, tạo tự động khi chưa có `data/customers.json`):

| Tên đăng nhập | Mật khẩu | Họ tên |
|---|---|---|
| `khach1` | `matkhau1` | Lan |
| `khach2` | `matkhau2` | Minh |

Khách khác tự đăng ký ngay ở `/login`. Đăng nhập xong hệ thống tự đưa tới đúng trang theo vai trò. Tên đăng nhập không trùng nhau giữa khách và nhân viên. Tài khoản khách lưu trong `data/customers.json`.

Danh sách phòng ban nằm trong `data/departments.json`. Thêm phòng là thêm một dòng ở đó rồi chạy lại server.

Muốn xoá sạch dữ liệu demo: tắt server rồi xoá thư mục `data/` (tài khoản demo sẽ được tạo lại).

### Sửa giao diện

Chỉ chạy thì không cần Node, vì bản build đã có sẵn trong `web-dist/`. Muốn sửa giao diện thì cần Node.js:

```bash
cd frontend
npm install
npm run dev       # xem thử ở http://localhost:5173, cần server Java đang chạy ở cổng 8080
npm run lint      # kiểm tra lỗi code
npm test          # test các hàm thuần và store
npm run build     # build ra ../web-dist cho server Java phục vụ
```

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
     Nhân viên  : http://192.168.1.62:8080/agent   (wlp0s20f3)
  (card ảo, máy khác KHÔNG dùng được: 172.18.0.1   (br-e70c2ee467ba))
```

**Bước 2 – Máy B:** nối **cùng mạng Wi-Fi** với máy A, mở trình duyệt vào địa chỉ trên.

**Bước 3 – Phân vai gợi ý:**

| Máy A (server) | Máy B |
|---|---|
| `http://localhost:8080/login`, đăng nhập `nv1` | `http://<IP-A>:8080/`, chọn phòng rồi bấm **Vào chat** |
| Cửa sổ ẩn danh: `/login`, đăng nhập `nv2` | Điện thoại hoặc tab ẩn danh: thêm 1–2 khách |

Log trên máy A hiện IP của máy B (ví dụ `Có kết nối mới từ máy 192.168.1.75`), và đây là bằng chứng kết nối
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

Ứng dụng không cần Internet: không dùng CDN, mọi file (kể cả font chữ) đều nằm trong `web-dist/`.

## 3. Kiến trúc

```
 Trình duyệt khách / nhân viên                     SERVER (1 tiến trình Java, 1 cổng 8080)
 ┌──────────────────────────┐        TCP      ┌────────────────────────────────────────────────┐
 │ index.html (một trang)   │ ─── HTTP GET ──▶│ luồng "accept": ServerSocket.accept()           │
 │ React (frontend/src)     │                 │      │ mỗi kết nối -> 1 luồng trong thread pool │
 │ ChatSocket:              │                 │      ▼                                          │
 │   tự kết nối lại,        │                 │ net/WebServer.handle(): đọc header HTTP         │
 │   outbox + cid,          │                 │   ├─ không phải Upgrade -> StaticFiles(web-dist)│
 │   heartbeat ứng dụng     │ ── Upgrade ────▶│   └─ Upgrade -> WebSocketHandshake, trả 101     │
 └──────────────────────────┘                 │              │                                  │
            ▲   frame WebSocket (JSON)        │              ▼                                  │
            └────────────────────────────────▶│ WebSocketConnection                             │
                                              │   luồng ĐỌC : giải mã frame -> onText()          │
                                              │   luồng GHI : hàng đợi gửi -> socket             │
                                              │              │                                  │
                                              │              ▼                                  │
                                              │ express/Router: xem "type" -> tìm route          │
                                              │   middlewares -> controllers -> services         │
                                              │   (chung MỘT khoá: Database.LOCK)                │
                                              │              ▼                                  │
                                              │ models (luồng "luu-file") -> data/*.json, *.log  │
                                              │ luồng "heartbeat": ping 10s, ngắt nếu 30s im     │
                                              │ luồng "jobs": NV offline > 30s, khách bỏ hàng    │
                                              └────────────────────────────────────────────────┘
```

### Các luồng (thread) trong server

| Luồng | Số lượng | Nhiệm vụ |
|---|---|---|
| `accept` | 1 | Chặn ở `accept()`, nhận kết nối TCP mới rồi giao cho pool |
| `conn-N` | 1 cho mỗi kết nối | Đọc header HTTP; nếu là WebSocket thì làm luồng **đọc** frame |
| `ws-ghi-N` | 1 cho mỗi WebSocket | Lấy frame từ **hàng đợi gửi riêng** rồi ghi ra socket |
| `heartbeat` | 1 | Cứ 10 s gửi PING; kết nối nào im lặng quá 30 s thì bị ngắt |
| `jobs` | 1 | Mỗi giây kiểm tra nhân viên mất kết nối quá 30 s, khách đang chờ vắng quá 3 phút, cuộc chat im lặng quá 15 phút |
| `luu-file` | 1 | Ghi file phiên/đánh giá theo đúng thứ tự, không giữ khoá |

**Vì sao client chậm không làm treo client khác?** Khi server gửi tin cho ai đó, nó chỉ `offer()` frame vào
`LinkedBlockingQueue` của kết nối đó, nên không bao giờ bị chặn. Nếu mạng của client chậm, chỉ luồng `ws-ghi` của
chính client đó bị chặn ở `write()`. Hàng đợi đầy (1000 frame) nghĩa là client không đọc kịp, và server sẽ ngắt client đó.

**An toàn luồng.** Mọi trạng thái dùng chung (phiên, hàng đợi, nhân viên) nằm trong `models/` và chỉ được truy cập
khi giữ `Database.LOCK`. `Router` giữ khoá này trong lúc xử lý một tin, nên mỗi lúc chỉ một tin được sửa dữ liệu. Trong khoá chỉ làm việc nhanh: gửi tin là đẩy vào hàng đợi, còn ghi file thì giao cho luồng
`luu-file`. Việc chậm duy nhất là băm PBKDF2 khi đăng nhập (khoảng 50–100 ms), nên được làm **ngoài khoá**.
Các biến đọc từ nhiều luồng ngoài khoá (`lastSeen`, `user`) được khai báo `volatile`; bộ đếm dùng `AtomicLong`/`AtomicBoolean`.

## 4. Giao thức tin nhắn

Kết nối: `ws://<host>:<cổng>/ws`. Mỗi frame text là một đối tượng JSON có trường `type`.

### Client → Server

| type | Ai gửi | Trường | Ý nghĩa |
|---|---|---|---|
| `departments` | Ai cũng được | — | Xem danh sách phòng ban |
| `register` | Chưa đăng nhập | `username` (3–30, a-z 0-9 _ .), `name` (≤50), `password` (≥8) | Khách tạo tài khoản, xong là nhận `signed_in` luôn |
| `login` | Chưa đăng nhập | `username`, `password` | Đăng nhập chung cho mọi vai trò, nhận `signed_in` rồi dùng token gọi `resume` |
| `history` | Khách đã đăng nhập | `department` | Xem lại các cuộc chat đã kết thúc của chính mình ở phòng đó, tối đa 10 cuộc gần nhất |
| `customer_join` | Khách đã đăng nhập | `issue` (≤300), `department` (thiếu thì vào phòng đầu tiên) | Tạo phiên mới, vào cuối hàng đợi của phòng; `issue` thành tin nhắn đầu tiên của khách. Mỗi phòng khách chỉ có một phiên đang mở, nhưng mở được nhiều phòng cùng lúc |
| `leave_note` | Khách đang chờ | `sessionId`, `contact` (≤100), `text` (≤1000) | Để lại lời nhắn và rời hàng đợi |
| `resume` | Cả hai | `token` | Vào trang chat hoặc kết nối lại bằng token, nhận toàn bộ trạng thái |
| `msg` | Cả hai | `sessionId`, `text` (≤2000), `cid` | Gửi tin. Khách không gửi `sessionId` thì là phiên mở gần nhất; gửi mã phiên của người khác thì bị từ chối. `cid` là mã do client sinh để chống trùng |
| `typing` | Cả hai | `sessionId`, `typing` (bool) | Báo "đang gõ" |
| `end_session` | Cả hai | `sessionId` | Kết thúc một phiên (khách đang chờ thì rời hàng đợi). Phiên im lặng quá 15 phút thì server tự đóng |
| `rate` | Khách | `sessionId`, `stars` (1–5), `comment` | Đánh giá, chỉ sau khi phiên kết thúc, mỗi phiên một lần |
| `transfer` | Nhân viên | `sessionId`, và `to` (username) hoặc `toDepartment` | Chuyển khách cho nhân viên khác, hoặc lên đầu hàng phòng khác. Khách đang có phiên khác ở phòng đó thì không chuyển được |
| `set_paused` | Nhân viên | `paused` (bool) | Tạm nghỉ hoặc nhận khách lại. Đang nghỉ thì không nhận khách mới, khách đang chat vẫn giữ |
| `note_done` | Nhân viên, quản lý | `noteId` | Đánh dấu lời nhắn đã xử lý |
| `agent_create` | Quản lý | `username`, `name`, `password` (≥8), `department` | Thêm nhân viên |
| `agent_set_disabled` | Quản lý | `username`, `disabled` | Khoá/mở khoá nhân viên; khoá thì bị đăng xuất ngay |
| `chat_watch` | Quản lý | `sessionId` | Mở xem một cuộc chat đang diễn ra; từ lúc đó nhận cả tin mới |
| `chat_unwatch` | Quản lý | — | Thôi xem |
| `chat_assign` | Quản lý | `sessionId`, `to` (username) | Giao khách của bất kỳ nhân viên nào cho người khác. Người nhận phải online, không tạm nghỉ và chưa đủ khách |
| `logout` | Nhân viên, quản lý | — | Đăng xuất; khách của nhân viên được đưa lên đầu hàng đợi |
| `leave` | Khách | — | Đăng xuất: kết thúc mọi phiên đang mở và thu hồi token |
| `ping` | Cả hai | — | Heartbeat ứng dụng, server trả `pong` |

### Server → Client

| type | Gửi cho | Trường chính | Ý nghĩa |
|---|---|---|---|
| `history` | Khách | `department`, `sessions[]` {id, createdAt, messages} | Các cuộc chat cũ ở phòng đã hỏi, cũ trước mới sau |
| `departments` | Người hỏi | `items[]` {id, name, online, waiting} | Danh sách phòng ban |
| `signed_in` | Người đăng nhập | `role` (customer/agent/manager), `token` | Đúng mật khẩu hoặc đăng ký xong. Trang đăng nhập cất token rồi chuyển sang `/chat` hoặc `/agent` |
| `customer_ok` | Khách | `token`, `username`, `name`, `hasSession`, `openSessions[]` {id, department} | `resume` thành công. `hasSession` = true thì ngay sau đó có các tin `state`, mỗi phiên một tin, phiên mở gần nhất trước |
| `joined` | Khách | `session` | Tạo phiên thành công |
| `state` | Khách | `session` {id, status, position, agentName, agentOnline, rating, messages[]} | Trạng thái đầy đủ khi kết nối lại |
| `status` | Khách | `sessionId`, `status` (waiting/active/ended), `position`, `agentName`, `agentOnline`, `department`, `departmentName`, `deptOnline`, `endReason` (ended/abandoned/note/idle), `canRate` | Trạng thái thay đổi, vị trí trong hàng đợi của phòng. `state` và `joined` cũng có các trường này |
| `note_saved` | Khách | — | Đã nhận lời nhắn |
| `login_ok` | Nhân viên, quản lý | `token`, `name`, `role`, `department`, `departmentName`, `departments[]`, `maxSessions`, `sessions[]` | `resume` thành công, kèm các phiên đang mở |
| `login_error` | Người đăng nhập | `message` | Sai tài khoản/mật khẩu (sai 5 lần thì bị ngắt) |
| `resume_failed` | Cả hai | — | Token không hợp lệ hoặc hết hạn |
| `session_start` | Nhân viên | `session` {id, customerName, issue, customerOnline, messages[]} | Được phân/chuyển một khách mới |
| `session_removed` | Nhân viên | `sessionId`, `reason` | Phiên đã được chuyển đi |
| `session_ended` | Nhân viên | `sessionId`, `by` | Phiên kết thúc |
| `message` | Hai phía của phiên, quản lý đang xem | `sessionId`, `message` {id, from, name, text, ts, cid} | Tin mới. `from` = customer/agent/system |
| `typing` | Phía bên kia | `sessionId`, `typing` | Đang gõ |
| `presence` | Phía bên kia | `sessionId`, `online` | Bên kia online/offline |
| `queue` | Nhân viên, quản lý | `items[]` {sessionId, name, issue, department, since, online} | Hàng đợi của phòng mình; quản lý thì mọi phòng |
| `notes` | Nhân viên, quản lý | `items[]` {id, department, name, contact, issue, text, ts} | Lời nhắn chưa xử lý của phòng mình; quản lý thì mọi phòng |
| `agents` | Nhân viên, quản lý | `agents[]` {username, name, department, online, paused, load}; quản lý thêm `disabled`, `ratingAvg`, `ratingCount` | Trạng thái nhân viên |
| `active_chats` | Quản lý | `items[]` {sessionId, name, issue, department, agent, agentName, agentOnline} | Mọi cuộc chat đang diễn ra, không kèm nội dung tin nhắn |
| `chat_view` | Quản lý | `session` (như `session_start`) | Nội dung cuộc chat vừa mở xem |
| `agent_saved` | Quản lý | `username` | Đã thêm hoặc khoá/mở khoá xong |
| `rated` | Khách | `sessionId`, `stars` | Đã ghi nhận đánh giá |
| `left` | Khách | — | Đã thoát, token không còn dùng được |
| `rate_limited` | Người gửi | `message` | Gửi quá nhanh, tin bị từ chối (client tự gửi lại) |
| `logged_out` | Nhân viên, quản lý | `message` nếu bị khoá | Đã đăng xuất |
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
| Chuẩn hóa dữ liệu | `controllers/Input` làm sạch mọi trường trước khi vào service: cắt khoảng trắng, bỏ ký tự ẩn, gộp dấu tiếng Việt về một kiểu, kiểm tra độ dài |
| Session token | 192 bit từ `SecureRandom`; token nhân viên chỉ nằm trong RAM |
| XSS | React tự escape mọi nội dung hiển thị, không dùng `dangerouslySetInnerHTML`; thêm header CSP `default-src 'self'` |
| Path traversal | Giải mã URL, `normalize()`, kiểm tra `startsWith(webRoot)` và `toRealPath()` (chặn cả symlink) |
| Giới hạn | Tin ≤ 2000 ký tự, tên ≤ 50, vấn đề ≤ 300, JSON lồng ≤ 32 cấp, frame ≤ 64 KB |
| Phân quyền | 3 role: khách, nhân viên, quản lý, kiểm tra ở `middlewares/Auth`. Nhân viên chỉ thấy hàng đợi và lời nhắn phòng mình; nhân viên chỉ gửi/kết thúc/chuyển được phiên **ACTIVE do chính mình phụ trách**; quản lý xem và giao lại được mọi phiên đang diễn ra nhưng không nhắn thay nhân viên; khách phải đăng nhập và chỉ thao tác trên phiên của mình (server bỏ qua `sessionId` khách gửi lên) |
| Dò mật khẩu | Sai 5 lần (cùng tài khoản + IP) thì chờ 5 phút, nối lại cũng vậy; username không tồn tại vẫn băm một lần để thời gian phản hồi như nhau |
| Token khách | Hết hạn sau 24 giờ không hoạt động; bấm Thoát thì thu hồi ngay |
| Chống spam | 5 tin/giây, dồn tối đa 20; cố gửi tiếp thì bị ngắt |
| Log | Không in mật khẩu, token hay nội dung tin nhắn; chỉ in kết nối mới, cảnh báo và lỗi |

Chi tiết từng lỗi đã sửa nằm trong `docs/security/`, mỗi lỗi một file.

## 7. Tổ chức source code

Xếp theo kiểu Express: `routes` → `middlewares` → `controllers` → `services` → `models`.
Chú thích từng thư mục, từng file nằm ở [`docs/architecture.md`](docs/architecture.md).
Luồng đi của từng chức năng và bảng Java đặt cạnh JS nằm ở [`docs/luongDi.md`](docs/luongDi.md).

```
Backend/
  Main.java, ChatApp.java   đọc tham số, dựng server
  routes/         lệnh nào, ai được gọi, vào controller nào
  middlewares/    kiểm tra vai trò, chống gửi quá nhanh
  controllers/    đọc và làm sạch req, gọi service, trả res
  services/       nghiệp vụ
  models/         dữ liệu: RAM + file trong data/
  entities/       một dòng dữ liệu có những trường nào
  jobs/           việc chạy mỗi giây
  configs/, constants/, utils/   con số chỉnh được, câu báo lỗi, hàm phụ
  express/        req, res, router.on(...) tự viết
  net/            mạng: TCP, HTTP, WebSocket
```

| File | Chức năng |
|---|---|
| `net/WebServer` | `ServerSocket` trên 0.0.0.0, luồng accept + thread pool, heartbeat |
| `net/HttpRequest`, `HttpResponse` | Đọc/phân tích header HTTP; ghi phản hồi ngắn |
| `net/StaticFiles` | Phục vụ file trong `web-dist/`, chặn path traversal; `/login`, `/chat`, `/agent` trả `index.html` |
| `net/WebSocketHandshake` | Bắt tay nâng cấp lên WebSocket |
| `net/WebSocketConnection` | Một kết nối: luồng đọc giải mã frame, hàng đợi gửi + luồng ghi riêng |
| `net/WebSocketFrame` | Opcode và đóng gói frame gửi đi |
| `frontend/src/main.jsx`, `App.jsx` | Điểm vào duy nhất; bảng địa chỉ nào ra trang nào (React Router) |
| `frontend/src/hooks/` | Hook dùng chung: mở/ngắt kết nối theo trang, tên tab |
| `frontend/src/pages/landing/` | Trang giới thiệu, chọn phòng; không nối WebSocket |
| `frontend/src/pages/customer/`, `agent/` | Màn khách (đăng nhập, khung chat có cột phòng ban), màn nhân viên: `components/`, `helpers/`, `hooks/`, `constants/` |
| `frontend/src/services/chatSocket` | Tự kết nối lại (0.5 s → 5 s), heartbeat ứng dụng |
| `frontend/src/services/customerChat`, `agentChat` | Nối server với store: nhận tin thì dispatch, người dùng bấm thì gửi lệnh |
| `frontend/src/services/outbox`, `typingNotifier`, `noticeTimer` | Gửi lại tin chưa xác nhận; báo đang gõ; thông báo tự ẩn |
| `frontend/src/store/slices/` | Trạng thái từng màn (Redux Toolkit) |
| `frontend/src/components/`, `layouts/` | Phần dùng chung: nút, avatar, danh sách tin, ô nhập, hộp hỏi lại, khung trang |
| `frontend/src/index.css`, `tailwind.config.js` | 5 màu gốc; cỡ chữ, khoảng cách, bo góc |
| `frontend/tests/` | Test giao diện, cây thư mục như `src/` |
| `web-dist/` | Bản build của `frontend/`, không sửa tay |
| `test/ChatTest` | Kiểm thử tích hợp bằng `java.net.http.WebSocket` và socket thô |

**Thêm một chức năng mới:** thêm một dòng `router.on("type", ...)` trong `routes/`, rồi viết hàm ở controller và service.

### Quy tắc phân công

- Mỗi phòng ban một hàng đợi. Khách mới vào **cuối** hàng của phòng đã chọn. Mỗi khi có thay đổi (khách mới, nhân viên online, phiên kết thúc, chuyển phiên),
  server lấy khách **đầu** hàng đợi giao cho nhân viên **online, không tạm nghỉ** của phòng đó đang có **ít phiên nhất** (tối đa 3).
  Bằng số phiên thì giao cho người **lâu nhất chưa nhắn tin** (`lastActiveAt`, cập nhật khi nhân viên gửi tin hoặc nhận khách).
- Nhân viên tạm nghỉ không được giao thêm khách, kể cả do đồng nghiệp chuyển hay quản lý giao. Cả phòng đều nghỉ thì khách thấy
  phòng chưa có ai trực và để lại lời nhắn được. Đăng xuất là hết trạng thái nghỉ; rớt mạng thì vẫn giữ.
- Khách đang chờ mà mất mạng vẫn giữ chỗ, nhưng chưa được giao cho ai. Vắng quá 3 phút thì bị loại khỏi hàng.
- Nhân viên mất kết nối: các phiên được giữ nguyên trong 30 s; khách thấy "nhân viên tạm offline".
  Quá 30 s thì các khách đó được đưa lên **đầu** hàng đợi (giữ thứ tự) và phân lại.
- Sau khi server khởi động lại: phiên đang chat chờ nhân viên cũ đăng nhập lại trong 30 s, quá hạn thì lên đầu hàng đợi;
  khách dùng token cũ để vào lại phiên. Nhân viên phải đăng nhập lại vì token nhân viên không lưu ra đĩa.

## 8. Kịch bản demo gợi ý (2 máy, khoảng 5 phút)

1. Máy A: `./run.sh`, chỉ cho giảng viên log khởi động và địa chỉ LAN.
2. Máy A: `/login`, đăng nhập `nv1`; cửa sổ ẩn danh đăng nhập `nv2`.
3. Máy B (và điện thoại nếu có): mở `http://<IP-A>:8080/`, chọn phòng, bấm **Vào chat**, đăng ký tài khoản. Trên log máy A, chỉ dòng
   `Có kết nối mới từ máy <IP-máy-B>`.
4. Chat hai chiều giữa máy A và máy B; chỉ "đang gõ", giờ gửi và số tin chưa đọc trên tab nhân viên.
5. Chuyển khách từ nv1 sang nv2.
6. Tắt Wi-Fi máy B 10 giây rồi bật lại: khách tự kết nối lại, lịch sử còn nguyên. (Hoặc `Ctrl+C` server rồi chạy lại.)
7. Kết thúc phiên, chấm sao trên máy B, mở `data/ratings.log` trên máy A.
8. `./test.sh`: 24 test tự động.

## 9. Hướng phát triển

- Gửi file/ảnh trong khung chat.
- Chatbot trả lời tự động khi chưa có nhân viên.
- Mã hoá TLS (HTTPS/WSS).
- Lưu trữ bằng cơ sở dữ liệu thay cho file JSON; tìm kiếm lịch sử, báo cáo thống kê.
- Quản lý đổi mật khẩu nhân viên; một nhân viên thuộc nhiều phòng.
- Dùng NIO/`Selector` hoặc virtual thread (JDK 21) để phục vụ hàng chục nghìn kết nối.
- Kiểm tra header `Origin`.
