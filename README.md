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
| Giám sát mạng (chỉ nhân viên) | http://localhost:8080/monitor.html |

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

### Chạy thử tải

```bash
./loadtest.sh                                   # Windows: loadtest.bat — mặc định 50/100/200/400 kết nối, 20 s mỗi mức
./loadtest.sh --levels 50,100 --seconds 10      # tuỳ chỉnh; thêm --rate 2 (tin/giây mỗi khách), --out file.csv
```

Công cụ tự chạy server ở tiến trình riêng với thư mục dữ liệu tạm, in bảng kết quả và ghi `loadtest_ketqua.csv` (xem mục 8).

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
 │   tự kết nối lại,        │                 │ WebServer.handle(): đọc header HTTP             │
 │   outbox + cid,          │                 │   ├─ không phải Upgrade -> serveStatic() (web/) │
 │   heartbeat ứng dụng     │ ── Upgrade ────▶│   └─ Upgrade: websocket -> handshake() 101      │
 └──────────────────────────┘                 │              │                                  │
            ▲   frame WebSocket (JSON)        │              ▼                                  │
            └────────────────────────────────▶│ WebSocketConnection                             │
                                              │   luồng ĐỌC : giải mã frame -> onText()          │
                                              │   luồng GHI : hàng đợi gửi -> socket             │
                                              │              │                                  │
                                              │              ▼                                  │
                                              │ ChatService (synchronized)                      │
                                              │   hàng đợi khách, phân công, chuyển, quyền       │
                                              │              │ chụp JSON                        │
                                              │              ▼                                  │
                                              │ Store (luồng "luu-file") -> data/*.json, *.log   │
                                              │ luồng "heartbeat": ping 5s (đo RTT), ngắt nếu 30s im│
                                              │ luồng "kiem-tra-nv": NV offline > 30s -> requeue │
                                              │                                                  │
                                              │ NetStats (khoá riêng): đếm frame/byte, 100 frame  │
                                              │   gần nhất  ◀── luồng đọc/ghi của mọi kết nối     │
                                              │ Monitor (luồng "giam-sat", 1 lần/giây): đọc       │
                                              │   NetStats -> gửi snapshot cho monitor.html       │
                                              │   (KHÔNG đụng khoá ChatService)                   │
                                              └────────────────────────────────────────────────┘
```

### Các luồng (thread) trong server

| Luồng | Số lượng | Nhiệm vụ |
|---|---|---|
| `accept` | 1 | Chặn ở `accept()`, nhận kết nối TCP mới rồi giao cho pool |
| `conn-N` | 1 cho mỗi kết nối | Đọc header HTTP; nếu là WebSocket thì làm luồng **đọc** frame |
| `ws-ghi-N` | 1 cho mỗi WebSocket | Lấy frame từ **hàng đợi gửi riêng** rồi ghi ra socket |
| `heartbeat` | 1 | Cứ 5 s gửi PING mang `nanoTime` (đo RTT); kết nối nào im lặng quá 30 s thì bị ngắt |
| `kiem-tra-nv` | 1 | Mỗi giây kiểm tra nhân viên mất kết nối quá 30 s |
| `luu-file` | 1 | Ghi file phiên/đánh giá theo đúng thứ tự, không giữ khoá |
| `giam-sat` | 1 | Mỗi giây tổng hợp số liệu từ `NetStats` và gửi cho các trang giám sát; không giữ khoá chat |

**Vì sao client chậm không làm treo client khác?** Khi server gửi tin cho ai đó, nó chỉ `offer()` frame vào
`LinkedBlockingQueue` của kết nối đó, nên không bao giờ bị chặn. Nếu mạng của client chậm, chỉ luồng `ws-ghi` của
chính client đó bị chặn ở `write()`. Hàng đợi đầy (1000 frame) nghĩa là client không đọc kịp, và server sẽ ngắt client đó.

**An toàn luồng.** Mọi trạng thái dùng chung (phiên, hàng đợi, nhân viên) nằm trong `ChatService` và chỉ được truy cập
trong `synchronized(this)`. Trong khoá chỉ làm việc nhanh: gửi tin là đẩy vào hàng đợi, còn ghi file thì giao cho luồng
`luu-file`. Việc chậm duy nhất là băm PBKDF2 khi đăng nhập (khoảng 50–100 ms), nên được làm **ngoài khoá**.
Các biến đọc từ nhiều luồng ngoài khoá (`lastSeen`, `attachment`, `label`, `rttNanos`) được khai báo `volatile`; bộ đếm dùng `AtomicLong`/`AtomicBoolean`.
Số liệu giám sát nằm riêng trong `NetStats`: bộ đếm mỗi kết nối chỉ có **một luồng ghi** (luồng đọc ghi số "vào", luồng ghi
ghi số "ra") nên chỉ cần `volatile`; bộ đếm toàn server là `AtomicLong`; nhật ký 100 frame là mảng vòng có khoá riêng.
Luồng `giam-sat` chỉ đọc những thứ này, nên trang giám sát không bao giờ chặn nghiệp vụ chat (đã có test giữ khoá
`ChatService` 2,5 s mà giám sát vẫn cập nhật đều).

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
| `seen` | Cả hai | `upTo` (id tin); nhân viên thêm `sessionId` | Đã xem đến tin `upTo`. Chỉ được tăng; id phải tồn tại |
| `monitor_subscribe` | Trang giám sát | `token` **hoặc** `username` + `password` | Xin xem số liệu mạng; chỉ tài khoản nhân viên hợp lệ |
| `ping` | Cả hai | — | Heartbeat ứng dụng, server trả `pong` |

### Server → Client

| type | Gửi cho | Trường chính | Ý nghĩa |
|---|---|---|---|
| `joined` | Khách | `token`, `session` | Tạo phiên thành công |
| `state` | Khách | `session` {status, position, agentName, agentOnline, rating, seenByAgent, seenByCustomer, messages[]} | Trạng thái đầy đủ khi kết nối lại |
| `status` | Khách | `status` (waiting/active/ended), `position`, `agentName`, `agentOnline` | Trạng thái thay đổi, vị trí trong hàng đợi |
| `login_ok` | Nhân viên | `token`, `name`, `maxSessions`, `sessions[]` | Đăng nhập/kết nối lại thành công, kèm các phiên đang mở |
| `login_error` | Nhân viên | `message` | Sai tài khoản/mật khẩu (sai 5 lần thì bị ngắt) |
| `resume_failed` | Cả hai | — | Token không hợp lệ hoặc hết hạn |
| `session_start` | Nhân viên | `session` {id, customerName, issue, customerOnline, seenByCustomer, seenByAgent, messages[]} | Được phân/chuyển một khách mới (`login_ok.sessions[]` cùng cấu trúc) |
| `session_removed` | Nhân viên | `sessionId`, `reason` | Phiên đã được chuyển đi |
| `session_ended` | Nhân viên | `sessionId`, `by` | Phiên kết thúc |
| `message` | Hai phía của phiên | `sessionId`, `message` {id, from, name, text, ts, cid} | Tin mới. `from` = customer/agent/system |
| `typing` | Phía bên kia | `typing`, (`sessionId`) | Đang gõ |
| `presence` | Phía bên kia | `online`, (`sessionId`) | Bên kia online/offline |
| `queue` | Mọi nhân viên | `items[]` {sessionId, name, issue, since} | Danh sách hàng đợi |
| `agents` | Mọi nhân viên | `agents[]` {username, name, online, load} | Trạng thái nhân viên |
| `rated` | Khách | `stars` | Đã ghi nhận đánh giá |
| `logged_out` | Nhân viên | — | Đã đăng xuất |
| `error` | Người gửi | `message` | Lỗi: JSON hỏng, thiếu quyền, tin quá dài... |
| `seen` | Phía bên kia | `sessionId`, `by` (customer/agent), `upTo` | Bên kia đã xem đến tin `upTo` → hiện "✓✓ Đã xem" |
| `monitor_ok` | Trang giám sát | `token`, `name` | Được xem; `token` giám sát dùng để kết nối lại (hết hạn khi nhân viên đăng xuất) |
| `monitor_error` | Trang giám sát | `message` | Không có quyền / sai mật khẩu / token hết hạn |
| `monitor` | Trang giám sát | `server`{connections, threads, framesInPerSec, framesOutPerSec, bytesIn, bytesOut, uptimeSec}, `history[]`, `conns[]`, `frames[]` | Snapshot mỗi giây (chi tiết ở mục 6) |
| `pong` | Người gửi | — | Trả lời `ping` |

### Không mất, không trùng tin khi kết nối lại

1. Mỗi tin có `id` tăng dần theo phiên (do server cấp) và `cid` do client cấp.
2. Tin client gửi được giữ trong **outbox** (localStorage/sessionStorage) cho tới khi server gửi lại tin có cùng `cid`.
3. Khi kết nối lại, client gửi `resume`. Server trả **toàn bộ lịch sử**, client vẽ lại từ đầu, bỏ khỏi outbox các tin đã có
   `cid` trong lịch sử, rồi gửi lại những tin còn lại.
4. Server bỏ qua tin có `cid` đã gặp, nên một tin gửi lại hai lần cũng chỉ được lưu một lần. Phía client cũng bỏ qua tin có `id` đã vẽ.

## 5. Chi tiết tầng mạng (RFC 6455)

- **Bắt tay** (`WebServer.handshake`): kiểm tra `GET /ws`, `Upgrade: websocket`, `Connection: Upgrade`,
  `Sec-WebSocket-Version: 13` (sai thì trả 426), key base64 dài 16 byte.
  Trả `101 Switching Protocols` với `Sec-WebSocket-Accept = base64(SHA-1(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))`.
- **Giải mã frame** (`WebSocketConnection.readLoop`): FIN/RSV/opcode; độ dài 7 bit, 16 bit (126) hoặc 64 bit (127);
  frame từ client **bắt buộc có mask**, payload được XOR với `key[i % 4]`.
- **Phân mảnh**: frame đầu có FIN=0, sau đó là các frame continuation (opcode 0) cho tới khi FIN=1. Control frame (ping)
  được phép chen giữa các mảnh.
- **Ping/Pong/Close**: nhận PING thì trả PONG cùng payload; nhận CLOSE thì đáp CLOSE cùng mã rồi đóng.
  Server tự ping mỗi 5 s, payload PING là 8 byte `System.nanoTime()` để đo RTT (mục 6); kết nối im lặng quá 30 s bị coi là chết. Trình duyệt không nhìn thấy ping ở tầng frame,
  nên client còn gửi `{"type":"ping"}` ở tầng ứng dụng để tự phát hiện mất mạng.
- **Giới hạn và mã đóng**: frame hoặc message > 64 KB → 1009 (kiểm tra *trước khi* cấp phát bộ nhớ); thiếu mask,
  RSV ≠ 0 hoặc control frame sai → 1002; UTF-8 sai → 1007; frame nhị phân → 1003; header HTTP > 8 KB thì bị từ chối;
  tối đa 500 kết nối đồng thời.

## 6. Trang giám sát mạng (`/monitor.html`)

Mở từ nút **📡 Giám sát mạng** trên trang nhân viên (dùng lại token đăng nhập), hoặc mở trực tiếp rồi đăng nhập bằng tài khoản
nhân viên. Server kiểm tra quyền: khách, kết nối chưa đăng nhập, token giả hoặc sai mật khẩu đều nhận `monitor_error`.
Kết nối giám sát có vai trò riêng: **không** được tính là nhân viên online, **không** được phân khách và không gửi được lệnh chat.

| Khu vực | Nội dung |
|---|---|
| Thẻ tổng quan | Số kết nối WebSocket, số luồng JVM (`ThreadMXBean`), frame vào/ra mỗi giây, tổng byte, thời gian chạy |
| Biểu đồ | Frame vào/ra mỗi giây trong 60 giây gần nhất, **tự vẽ bằng canvas 2D** (không dùng thư viện) |
| Bảng kết nối | IP:cổng, vai trò, giờ kết nối, thời lượng, **RTT**, số frame và byte vào/ra, độ dài hàng đợi gửi (tô vàng nếu > 50) |
| 100 frame gần nhất | Giờ, kết nối, chiều, opcode, FIN, mask, độ dài. **Chỉ header** – không có nội dung, mật khẩu hay token |

**Đo RTT.** Luồng `heartbeat` gửi PING với payload 8 byte = `System.nanoTime()` và nhớ giá trị đó là "PING đang chờ".
RFC 6455 bắt buộc PONG trả lại đúng payload, nên khi nhận PONG: nếu payload khớp PING đang chờ thì
`RTT = nanoTime() hiện tại − giá trị trong payload`. PONG lạ (tự phát, payload sai, hoặc trả lời một PING cũ đã bị thay) bị bỏ qua.
Trình duyệt tự trả PONG nên RTT đo được cho mọi trình duyệt mà không cần JS. RTT cập nhật mỗi 5 s (theo chu kỳ PING).

**Không giữ khoá chat.** Luồng `giam-sat` chỉ đọc `NetStats` (xem mục 3), dựng JSON rồi `send()` vào hàng đợi của từng trang giám sát.

## 7. Đã gửi / Đã xem

- Tin của mình hiện **✓ Đã gửi** khi server đã nhận và phát lại (có `id`), **✓✓ Đã xem** khi bên kia báo đã xem tới id đó.
- Client chỉ gửi `seen` khi **khung chat của phiên đó đang mở và tab đang hiển thị** (`document.visibilityState === 'visible'`):
  nhân viên đang ở phiên khác hoặc thu nhỏ trình duyệt thì tin vẫn là "Đã gửi" và tăng số tin chưa đọc; mở lại thì báo ngay.
- Server kiểm tra quyền như khi gửi tin (nhân viên chỉ với phiên ACTIVE của mình, giám sát/chưa đăng nhập bị từ chối),
  `upTo` phải là id có thật (1..seq) và **chỉ được tăng** (giá trị nhỏ hơn bị bỏ qua, vì gói có thể đến trễ hoặc được gửi lại).
- Mốc `seenByCustomer`/`seenByAgent` được lưu trong file phiên và trả lại khi kết nối lại (`state`, `login_ok`), nên
  ✓✓ và số tin chưa đọc vẫn đúng sau khi rớt mạng hoặc khởi động lại server. File phiên của bản cũ không có hai trường này
  vẫn đọc được (mặc định 0).

## 8. Thử tải (`loadtest.sh` / `loadtest.bat`)

**Cách đo.** Mỗi mức tạo một thư mục dữ liệu tạm với đủ nhân viên giả (`ceil(N/4)` nhân viên, mỗi người 3 khách, phần còn lại
là khách → mọi khách đều có một cặp chat thật), chạy `chat.Main` ở **tiến trình JVM riêng**, mở N kết nối WebSocket
(`java.net.http`). Mỗi khách gửi 2 tin/giây; nhân viên trả lời ngay mỗi tin nhận được. Nội dung tin chứa `System.nanoTime()`
lúc gửi; **phía bên kia** lấy thời điểm nhận trừ đi → độ trễ đầu-cuối *client gửi → server → client nhận*. Sau 20 s ngừng gửi,
chờ thêm 3 s rồi tính. "Mất" = số tin đã gửi mà phía bên kia chưa nhận. Tài khoản giả dùng PBKDF2 1 000 vòng cho nhanh,
chỉ trong thư mục tạm; `data/` không bị đụng tới. Tổng kết nối luôn dưới giới hạn 500.

**Kết quả đo thật** (23/12/2026, `loadtest_ketqua.csv`):

Máy: Intel Core i5-1145G7 @ 2.60 GHz (8 luồng phần cứng), RAM 15,3 GB, Arch Linux 7.3.9, OpenJDK 27.0.1.1.
**Client và server chạy cùng một máy** (kết nối qua localhost), nên số liệu không gồm độ trễ mạng thật và hai bên tranh CPU với nhau.

| Kết nối | NV / Khách | Đã gửi | Đã nhận | Mất | Lỗi | Tin/giây | TB (ms) | p50 (ms) | p95 (ms) | p99 (ms) |
|---|---|---|---|---|---|---|---|---|---|---|
| 50 | 13 / 37 | 2 960 | 2 960 | 0 | 0 | 148 | 0,43 | 0,38 | 0,91 | 1,32 |
| 100 | 25 / 75 | 6 000 | 6 000 | 0 | 0 | 300 | 0,26 | 0,21 | 0,55 | 0,89 |
| 200 | 50 / 150 | 12 000 | 12 000 | 0 | 0 | 600 | 0,18 | 0,12 | 0,34 | 1,00 |
| 400 | 100 / 300 | 24 000 | 24 000 | 0 | 0 | 1 200 | 0,14 | 0,10 | 0,22 | 0,93 |

Nhận xét: ở cả 4 mức không có lỗi và không mất tin. Độ trễ trung bình *giảm* khi tải tăng – nhiều khả năng do mỗi mức
dùng một JVM server mới, mức nhiều tin làm JIT biên dịch đường xử lý nhanh hơn và CPU ít rơi vào chế độ tiết kiệm điện;
đây là giả thuyết, chưa được kiểm chứng riêng. Số liệu trên một máy khác hoặc qua Wi-Fi sẽ khác; hãy chạy lại `./loadtest.sh`
trên máy demo. Log server trong lúc thử tải được ghi vào file trong thư mục tạm (không in ra console).

## 9. Bảo mật cơ bản

| Nội dung | Cách làm |
|---|---|
| Mật khẩu | PBKDF2-HMAC-SHA256, 120 000 vòng, salt 16 byte ngẫu nhiên; so sánh bằng `MessageDigest.isEqual` (thời gian hằng số) |
| Session token | 192 bit từ `SecureRandom`; token nhân viên chỉ nằm trong RAM |
| XSS | Mọi nội dung hiển thị đều gán bằng `textContent`; thêm header CSP `default-src 'self'` |
| Path traversal | Giải mã URL, `normalize()`, kiểm tra `startsWith(webRoot)` và `toRealPath()` (chặn cả symlink) |
| Giới hạn | Tin ≤ 2000 ký tự, tên ≤ 50, vấn đề ≤ 300, JSON lồng ≤ 32 cấp, frame ≤ 64 KB |
| Phân quyền | Server gắn danh tính vào kết nối. Lệnh của nhân viên kiểm tra role; nhân viên chỉ gửi/kết thúc/chuyển được phiên **ACTIVE do chính mình phụ trách**; khách chỉ thao tác trên phiên của mình (server bỏ qua `sessionId` khách gửi lên) |
| Dò mật khẩu | Sai 5 lần trên một kết nối thì bị ngắt; username không tồn tại vẫn băm một lần để thời gian phản hồi như nhau |
| Log | Không in mật khẩu, token hay nội dung tin nhắn; chỉ in loại tin, phân công, kết nối/ngắt |
| Trang giám sát | Chỉ nhân viên hợp lệ (kiểm tra ở server); snapshot chỉ có số liệu và header frame, không có payload/token |

## 10. Giải thích từng lớp

| Lớp | Vai trò |
|---|---|
| `Main` | Đọc tham số dòng lệnh; tạo `Store`, `ChatService`, `WebServer`, `Monitor`; in địa chỉ LAN; shutdown hook lưu dữ liệu |
| `WebServer` | `ServerSocket` trên 0.0.0.0, luồng accept + thread pool; phân tích HTTP; phục vụ file tĩnh an toàn; bắt tay WebSocket; luồng heartbeat |
| `WebSocketConnection` | Một kết nối WebSocket: luồng đọc giải mã frame (mask, 7/16/64 bit, phân mảnh, ping/pong/close, giới hạn); hàng đợi gửi + luồng ghi riêng; đếm frame/byte, đo RTT bằng PING mang `nanoTime` |
| `NetStats` | Số liệu tầng mạng dùng chung: danh sách kết nối, bộ đếm tổng, nhật ký 100 frame gần nhất (chỉ header) |
| `Monitor` | Luồng `giam-sat`: mỗi giây tính frame/giây, giữ lịch sử 60 s, dựng snapshot và gửi cho trang giám sát |
| `ChatService` | Toàn bộ nghiệp vụ: hàng đợi khách, phân công (ít phiên nhất, tối đa 3), chuyển phiên, kết thúc, đánh giá, đang gõ, đã xem, online/offline, kết nối lại, requeue khi nhân viên mất kết nối > 30 s, kiểm tra quyền, xác thực trang giám sát |
| `Store` | Lưu `data/sessions/<id>.json` (ghi file tạm rồi đổi tên nguyên tử), `data/ratings.log`, `data/agents.json`; nạp lại khi khởi động |
| `Json` | Bộ đọc/ghi JSON tự viết (giới hạn độ sâu, escape đúng chuẩn) |
| `PasswordUtil` | Băm/kiểm tra mật khẩu PBKDF2, sinh token ngẫu nhiên |
| `Log` | In log có giờ, mức, tên luồng |
| `web/common.js` | `ChatSocket`: tự kết nối lại (0.5 s → 5 s), heartbeat ứng dụng; hàm vẽ tin bằng `textContent` |
| `web/customer.js` | Màn hình khách: tham gia, vị trí hàng đợi, chat, outbox, kết thúc, chấm sao |
| `web/agent.js` | Màn hình nhân viên: đăng nhập, danh sách phiên + số tin chưa đọc, hàng đợi, danh sách nhân viên, chuyển, kết thúc, đã xem |
| `web/monitor.js` | Trang giám sát: đăng nhập, thẻ tổng quan, biểu đồ canvas, bảng kết nối, bảng 100 frame |
| `test/chat/ChatTest` | 10 kiểm thử tích hợp bằng `java.net.http.WebSocket` và socket thô |
| `test/chat/LoadTest` | Công cụ thử tải: server tiến trình riêng, dữ liệu tạm, đo độ trễ p50/p95/p99, xuất CSV |

### Quy tắc phân công

- Khách mới vào **cuối** hàng đợi. Mỗi khi có thay đổi (khách mới, nhân viên online, phiên kết thúc, chuyển phiên),
  server lấy khách **đầu** hàng đợi giao cho nhân viên **online** đang có **ít phiên nhất** (tối đa 3).
- Nhân viên mất kết nối: các phiên được giữ nguyên trong 30 s; khách thấy "nhân viên tạm offline".
  Quá 30 s thì các khách đó được đưa lên **đầu** hàng đợi (giữ thứ tự) và phân lại.
- Sau khi server khởi động lại: phiên đang chat chờ nhân viên cũ đăng nhập lại trong 30 s, quá hạn thì lên đầu hàng đợi;
  khách dùng token cũ để vào lại phiên. Nhân viên phải đăng nhập lại vì token nhân viên không lưu ra đĩa.

## 11. Kịch bản demo gợi ý (2 máy, khoảng 7 phút)

1. Máy A: `./run.sh`, chỉ cho giảng viên log khởi động và địa chỉ LAN.
2. Máy A: `agent.html`, đăng nhập `nv1`; bấm **📡 Giám sát mạng** để mở trang giám sát ở cửa sổ mới, đặt cạnh nhau.
   Cửa sổ ẩn danh: đăng nhập `nv2`.
3. Máy B (và điện thoại nếu có): mở `http://<IP-A>:8080/`, vào làm khách. Trên trang giám sát chỉ dòng kết nối mới
   có **IP của máy B** (không phải 127.0.0.1) và vai trò "khách"; trên log máy A chỉ dòng `BẮT TAY ... /<IP-máy-B>` và `PHÂN CÔNG`.
4. So sánh **RTT**: kết nối từ máy A (localhost) khoảng dưới 1 ms, kết nối từ máy B qua Wi-Fi thường vài ms trở lên.
   Biểu đồ frame/giây nhảy lên khi chat; bảng 100 frame hiện TEXT/PING/PONG, mask=1 cho chiều vào, mask=0 chiều ra.
5. Chat hai chiều: "đang gõ", giờ gửi, **✓ Đã gửi** → **✓✓ Đã xem** khi nhân viên mở phiên; thu nhỏ trình duyệt của nhân viên
   rồi gửi tin từ máy B → vẫn "Đã gửi" và tăng số chưa đọc, mở lại → "Đã xem".
6. Chuyển khách từ nv1 sang nv2.
7. Tắt Wi-Fi máy B 10 giây rồi bật lại: trên trang giám sát kết nối của máy B biến mất rồi xuất hiện lại; khách tự kết nối lại,
   lịch sử và ✓✓ còn nguyên. (Hoặc `Ctrl+C` server rồi chạy lại.)
8. Kết thúc phiên, chấm sao trên máy B, mở `data/ratings.log` trên máy A.
9. `./test.sh`: 10 test tự động. Nếu còn thời gian: `./loadtest.sh --levels 50,100 --seconds 10` và giải thích bảng p50/p95/p99.

## 12. Hướng phát triển

- Gửi file/ảnh trong khung chat.
- Chatbot trả lời tự động khi chưa có nhân viên.
- Mã hoá TLS (HTTPS/WSS).
- Lưu trữ bằng cơ sở dữ liệu thay cho file JSON; tìm kiếm lịch sử, báo cáo thống kê.
- Trang quản trị tạo/xoá tài khoản nhân viên, đổi mật khẩu.
- Dùng NIO/`Selector` hoặc virtual thread (JDK 21) để phục vụ hàng chục nghìn kết nối.
- Kiểm tra header `Origin`, giới hạn tần suất gửi tin và đăng nhập theo IP.
- Giám sát: lưu lịch sử số liệu ra file, cảnh báo khi RTT/hàng đợi vượt ngưỡng, xuất số liệu cho Prometheus.
- Đã xem: hiển thị "đã xem lúc HH:mm", hỗ trợ nhiều nhân viên cùng xem một phiên.
- Thử tải: chạy client trên máy khác qua LAN để đo cả độ trễ mạng thật; thêm mức gần 500 kết nối và tăng tốc độ gửi
  cho tới khi xuất hiện mất tin, để tìm ngưỡng chịu tải.
