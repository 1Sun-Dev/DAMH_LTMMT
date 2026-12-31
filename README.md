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

**Tài khoản demo** (tạo tự động ở lần chạy đầu, mật khẩu được băm PBKDF2):

| Tên đăng nhập | Mật khẩu | Họ tên | Vai trò |
|---|---|---|---|
| `nv1` | `matkhau1` | Nguyễn Văn An | Nhân viên Tư vấn |
| `nv2` | `matkhau2` | Trần Thị Bình | Nhân viên Tư vấn |
| `nv3` | `matkhau3` | Lê Minh Châu | Nhân viên Kỹ thuật |
| `nv4` | `matkhau4` | Phạm Quốc Dũng | Nhân viên Thanh toán |
| `nv5` | `matkhau5` | Hoàng Thu Hà | Nhân viên Bảo hành |
| `nv6` | `matkhau6` | Vũ Đức Khang | Nhân viên Khiếu nại |
| `ql1` | `matkhauql1` | Đỗ Mai Lan | Quản lý |

**Tài khoản khách demo** (cũng đăng nhập ở `/login`, cũng tạo tự động ở lần chạy đầu):

| Tên đăng nhập | Mật khẩu | Họ tên |
|---|---|---|
| `khach1` | `matkhau1` | Lan |
| `khach2` | `matkhau2` | Minh |

Khách khác tự đăng ký ngay ở `/login`. Đăng nhập xong hệ thống tự đưa tới đúng trang theo vai trò. Tên đăng nhập không trùng nhau giữa khách và nhân viên.

### Dữ liệu: một file `data/db.json`

Đồ án không dùng SQL. Mọi dữ liệu nằm trong một file JSON, mỗi khóa là một bảng:

| Bảng | Có gì |
|---|---|
| `departments` | Phòng ban: tên, có đang ẩn không |
| `agents` | Nhân viên, quản lý: mật khẩu đã băm, vai trò, phòng, có bị khóa không, có phải đổi mật khẩu không |
| `customers` | Khách: mật khẩu đã băm, token và hạn của token, bị chặn lúc nào và vì sao |
| `sessions` | Phiên chat: khách nào, ai phụ trách, trạng thái, toàn bộ tin nhắn, đã xem tới đâu |
| `notes` | Lời nhắn khách để lại |
| `ratings` | Lịch sử chấm sao |
| `media` | Ảnh, video đã gửi: thuộc phiên nào, loại thật, dung lượng, ai gửi. Nội dung file nằm riêng ở `data/uploads/<mã>` |
| `audit` | Nhật ký thao tác của quản lý, giữ 5000 dòng gần nhất |
| `templates` | Câu trả lời mẫu |
| `settings` | Giờ làm việc |

- **Bật server:** đọc cả file vào RAM. **Lúc chạy:** đọc, sửa trong RAM; dữ liệu đổi thì 0,3 giây sau ghi lại cả file.
- Ghi ra file tạm rồi mới đổi tên, nên mất điện giữa chừng không làm hỏng file cũ. Bấm Ctrl+C thì ghi nốt rồi mới tắt; bị tắt ngang thì có thể mất thay đổi trong khoảng 0,3 giây cuối.
- **Muốn sửa tay**  thì tắt server trước, vì server đang chạy sẽ ghi đè. File sai cú pháp thì server không chạy và báo lỗi, không đè lên file của bạn.
- `db.lock` để hai server không dùng chung một thư mục dữ liệu.
- Dữ liệu của bản cũ (`agents.json`, `customers.json`, `sessions/`...) được gom vào `db.json` ở lần chạy đầu. File cũ vẫn để nguyên nhưng không dùng nữa.
- `data/` không đưa lên git vì có mật khẩu đã băm và nội dung chat.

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

### Chạy thử tải

```bash
./loadtest.sh                                   # Windows: loadtest.bat, mặc định 50/100/200/400 kết nối, 20 giây mỗi mức
./loadtest.sh --levels 50,100 --seconds 10      # đổi mức; thêm --rate 1 (tin/giây mỗi khách), --out file.csv
```

Công cụ tự bật một server riêng với dữ liệu tạm, in bảng kết quả và ghi `loadtest_ketqua.csv` (xem mục 8).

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
                                              │ models (luồng "luu-file") -> data/db.json        │
                                              │ luồng "heartbeat": ping 5s (đo RTT), 30s im: ngắt│
                                              │ luồng "jobs": NV offline > 30s, khách bỏ hàng    │
                                              └────────────────────────────────────────────────┘
```

### Các luồng (thread) trong server

| Luồng | Số lượng | Nhiệm vụ |
|---|---|---|
| `accept` | 1 | Chặn ở `accept()`, nhận kết nối TCP mới rồi giao cho pool |
| `conn-N` | 1 cho mỗi kết nối | Đọc header HTTP; nếu là WebSocket thì làm luồng **đọc** frame |
| `ws-ghi-N` | 1 cho mỗi WebSocket | Lấy frame từ **hàng đợi gửi riêng** rồi ghi ra socket |
| `heartbeat` | 1 | Cứ 5 s gửi PING mang giờ gửi để đo RTT; kết nối nào im lặng quá 30 s thì bị ngắt |
| `jobs` | 1 | Mỗi giây kiểm tra nhân viên mất kết nối quá 30 s, khách đang chờ vắng quá 3 phút, cuộc chat im lặng quá 15 phút |
| `luu-file` | 1 | Ghi `db.json`: giữ khoá một lát để chụp dữ liệu, còn ghi ra đĩa thì ngoài khoá |
| `giam-sat` | 1 | Mỗi giây gửi số liệu mạng cho quản lý đang xem; không đụng khoá chat |

**Vì sao client chậm không làm treo client khác?** Khi server gửi tin cho ai đó, nó chỉ `offer()` frame vào
`LinkedBlockingQueue` của kết nối đó, nên không bao giờ bị chặn. Nếu mạng của client chậm, chỉ luồng `ws-ghi` của
chính client đó bị chặn ở `write()`. Hàng đợi đầy (1000 frame) nghĩa là client không đọc kịp, và server sẽ ngắt client đó.

**An toàn luồng.** Mọi trạng thái dùng chung (phiên, hàng đợi, nhân viên) nằm trong `models/` và chỉ được truy cập
khi giữ `Database.LOCK`. `Router` giữ khoá này trong lúc xử lý một tin, nên mỗi lúc chỉ một tin được sửa dữ liệu. Trong khoá chỉ làm việc nhanh: gửi tin là đẩy vào hàng đợi, còn ghi file thì giao cho luồng
`luu-file`. Việc chậm duy nhất là băm PBKDF2 khi đăng nhập (khoảng 50–100 ms), nên được làm **ngoài khoá**.
Các biến đọc từ nhiều luồng ngoài khoá (`lastSeen`, `user`, `rttNanos`) được khai báo `volatile`; bộ đếm dùng `AtomicLong`/`AtomicBoolean`.
Số liệu giám sát nằm riêng trong `net/NetStats`, nên trang giám sát không bao giờ làm chậm việc chat (đã có test giữ khoá chat 2,5 s mà số liệu vẫn tới đều).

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
| `msg` | Cả hai | `sessionId`, `text` (≤2000), `cid`, `replyTo` (mã tin gốc, có thể thiếu) | Gửi tin. `replyTo` là trả lời một tin trong cùng cuộc chat; tin gốc không còn thì vẫn gửi, bỏ phần trích. Khách không gửi `sessionId` thì là phiên mở gần nhất; gửi mã phiên của người khác thì bị từ chối. `cid` là mã do client sinh để chống trùng |
| `typing` | Cả hai | `sessionId`, `typing` (bool) | Báo "đang gõ" |
| `seen` | Cả hai | `sessionId`, `upTo` (mã tin) | Đã đọc tới tin `upTo`. Mã phải có thật và chỉ được tăng |
| `react` | Cả hai | `sessionId`, `messageId`, `reaction` (heart, like, haha, wow, sad, angry) | Thả cảm xúc. Mỗi phía một cảm xúc cho mỗi tin; gửi tên khác là đổi, thiếu `reaction` là bỏ |
| `recall` | Cả hai | `sessionId`, `messageId` | Thu hồi tin của chính mình trong vòng 24 giờ (`Config.recallLimitMs`): xoá hẳn chữ và file ở server. Không thu hồi được câu mở đầu, và tin của nhân viên phụ trách trước |
| `message_remove` | Quản lý | `sessionId`, `messageId` | Gỡ tin vi phạm của bất kỳ ai, cả ở cuộc đã kết thúc: xoá như thu hồi, tin có thêm `removedBy: manager`; ghi nhật ký |
| `pin` | Cả hai | `sessionId`, `messageId` | Ghim một tin cho cả hai bên thấy, mỗi cuộc chat một tin. `messageId` = 0 là bỏ ghim |
| `customer_history` | Nhân viên, quản lý | `sessionId` | Các cuộc chat khác của khách ở phiên này, mọi phòng, tối đa 30 cuộc gần nhất. Nhân viên phải đang phụ trách phiên đó |
| `end_session` | Cả hai | `sessionId` | Kết thúc một phiên (khách đang chờ thì rời hàng đợi). Phiên im lặng quá 15 phút thì server tự đóng |
| `rate` | Khách | `sessionId`, `stars` (1–5), `comment` | Đánh giá, chỉ sau khi phiên kết thúc, mỗi phiên một lần |
| `queue_pick` | Nhân viên | `sessionId` | Tự chọn một khách đang chờ ở phòng mình, không cần đúng thứ tự, được vượt số khách tối đa của mình. Đang tạm nghỉ hoặc khách đang mất kết nối thì bị từ chối |
| `transfer` | Nhân viên | `sessionId`, và `to` (username) hoặc `toDepartment` | Chuyển khách cho nhân viên khác, hoặc lên đầu hàng phòng khác. Khách đang có phiên khác ở phòng đó thì không chuyển được |
| `set_paused` | Nhân viên | `paused` (bool) | Tạm nghỉ hoặc nhận khách lại. Đang nghỉ thì không nhận khách mới, khách đang chat vẫn giữ |
| `note_done` | Nhân viên, quản lý | `noteId` | Đánh dấu lời nhắn đã xử lý |
| `agent_create` | Quản lý | `username`, `name`, `password` (≥8), `department` | Thêm nhân viên |
| `agent_update` | Quản lý | `username`, `name`, `department` | Sửa họ tên, chuyển phòng. Khách đang chat vẫn do người này tiếp cho xong |
| `agent_reset_password` | Quản lý | `username`, `password` (≥8) | Đặt mật khẩu tạm: người đó bị đăng xuất ngay, đăng nhập lại thì phải đổi mật khẩu rồi mới dùng được lệnh khác |
| `agent_set_disabled` | Quản lý | `username`, `disabled` | Khoá/mở khoá nhân viên; khoá thì bị đăng xuất ngay |
| `agent_set_max` | Quản lý | `username`, `max` (1–20) | Số khách tối đa máy tự giao cho nhân viên này. Tăng thì khách đang chờ vào ngay; giảm thì không ai bị đuổi |
| `chat_watch` | Quản lý | `sessionId` | Mở xem một cuộc chat đang diễn ra; từ lúc đó nhận cả tin mới |
| `chat_unwatch` | Quản lý | — | Thôi xem |
| `chat_assign` | Quản lý | `sessionId`, `to` (username) | Giao khách của bất kỳ nhân viên nào cho người khác. Người nhận phải online, không tạm nghỉ và chưa đủ khách |
| `chat_whisper` | Quản lý | `sessionId`, `text` (≤2000), `cid` | Nhắn riêng cho nhân viên đang phụ trách. Khách không nhận, tải lại trang cũng không thấy |
| `announce` | Quản lý | `target` (all/department/agent), `targetId` (mã phòng hoặc tên đăng nhập), `text` (≤1000) | Gửi thông báo cho nhân viên. Người nhận chốt lúc gửi (nhân viên đang dùng, không tính người bị khóa) |
| `announcement_read` | Nhân viên | `id` | Đánh dấu đã đọc một thông báo của mình |
| `chat_take_over` | Quản lý | `sessionId` | Tiếp quản: nhân viên cũ rời cuộc, quản lý thành người phụ trách và nhắn, gửi ảnh, kết thúc như nhân viên |
| `chat_search` | Quản lý | `from`, `to` (yyyy-MM-dd), `text`, `department`, `agent` (ba trường sau để trống được) | Tìm cuộc chat đã kết thúc, gõ không dấu cũng ra |
| `chat_record` | Quản lý | `sessionId` | Đọc lại một cuộc đã kết thúc |
| `report` | Quản lý | `from`, `to` (tối đa 92 ngày) | Xem báo cáo |
| `audit` | Quản lý | — | Xem 200 dòng nhật ký gần nhất. Không có lệnh sửa hay xóa nhật ký |
| `department_create`, `department_rename`, `department_hide` | Quản lý | `name`; `id`, `name`; `id`, `hidden` | Thêm, đổi tên, ẩn phòng ban. Phòng ẩn không nhận khách mới, cuộc đang mở vẫn chạy; phải còn ít nhất một phòng hiện |
| `hours_save` | Quản lý | `enabled`, `days` ("1,2,3", 1 = thứ Hai), `open`, `close` ("08:00") | Đặt giờ làm việc |
| `faq_save`, `faq_remove` | Quản lý | `id` (trống = thêm mới), `keywords` (cụm từ khóa cách nhau bằng dấu phẩy, ≤200), `answer` (≤1000); `id` | Lưu, xóa câu hỏi thường gặp cho bot |
| `template_save`, `template_remove` | Quản lý | `id` (trống = thêm mới), `title`, `text`; `id` | Lưu, xóa câu trả lời mẫu |
| `customer_block`, `customer_unblock` | Quản lý | `username`, `reason`; `username` | Chặn khách spam (đóng mọi cuộc chat, đăng xuất ngay), bỏ chặn |
| `blocked_customers` | Quản lý | — | Danh sách khách đang bị chặn |
| `monitor_start`, `monitor_stop` | Quản lý | — | Bắt đầu, thôi nhận số liệu mạng mỗi giây |
| `logout` | Nhân viên, quản lý | — | Đăng xuất; khách của nhân viên được đưa lên đầu hàng đợi |
| `leave` | Khách | — | Đăng xuất: kết thúc mọi phiên đang mở và thu hồi token |
| `profile_update` | Mọi vai trò | `name` (≤50), `phone` (không bắt buộc, 8-20 chữ số), `email` (không bắt buộc, ≤100) | Lưu profile của chính mình |
| `password_change` | Mọi vai trò | `oldPassword`, `newPassword` (≥8) | Đổi mật khẩu; sai mật khẩu cũ nhiều lần thì bị chặn như lúc đăng nhập |
| `avatar_remove` | Mọi vai trò | — | Bỏ ảnh đại diện, quay về chữ cái đầu |
| `ping` | Cả hai | — | Heartbeat ứng dụng, server trả `pong` |

### Server → Client

| type | Gửi cho | Trường chính | Ý nghĩa |
|---|---|---|---|
| `history` | Khách | `department`, `sessions[]` {id, createdAt, messages} | Các cuộc chat cũ ở phòng đã hỏi, cũ trước mới sau |
| `departments` | Khách hỏi; nhân viên, quản lý khi phòng ban đổi | `items[]` {id, name, online, waiting}, khách có thêm `hours` {open, text}, nhân viên có thêm `hidden` trong từng phòng | Danh sách phòng ban, và bây giờ có trong giờ làm việc không |
| `signed_in` | Người đăng nhập | `role` (customer/agent/manager), `token` | Đúng mật khẩu hoặc đăng ký xong. Trang đăng nhập cất token rồi chuyển sang `/chat` hoặc `/agent` |
| `customer_ok` | Khách | `token`, `username`, `name`, `hasSession`, `openSessions[]` {id, department} | `resume` thành công. `hasSession` = true thì ngay sau đó có các tin `state`, mỗi phiên một tin, phiên mở gần nhất trước |
| `joined` | Khách | `session` | Tạo phiên thành công |
| `state` | Khách | `session` {id, status, position, agentName, agentOnline, rating, seenByAgent, seenByCustomer, messages[]} | Trạng thái đầy đủ khi kết nối lại |
| `status` | Khách | `sessionId`, `status` (waiting/active/ended), `position`, `agentName`, `agentOnline`, `department`, `departmentName`, `deptOnline`, `endReason` (ended/abandoned/note/idle), `canRate` | Trạng thái thay đổi, vị trí trong hàng đợi của phòng. `state` và `joined` cũng có các trường này |
| `note_saved` | Khách | — | Đã nhận lời nhắn |
| `login_ok` | Nhân viên, quản lý | `token`, `name`, `role`, `department`, `departmentName`, `departments[]`, `maxSessions`, `mustChangePassword`, `sessions[]` | `resume` thành công, kèm các phiên đang mở. `mustChangePassword` = true thì giao diện hiện màn đổi mật khẩu |
| `templates` | Nhân viên, quản lý | `items[]` {id, title, text} | Câu trả lời mẫu |
| `hours` | Quản lý | `hours` {enabled, days, open, close} | Giờ làm việc đang đặt |
| `chat_results`, `chat_record` | Quản lý | `total`, `items[]`; `session` kèm `messages[]` | Kết quả tra cứu (tối đa 50 cuộc mới nhất), và một cuộc mở ra đọc |
| `report` | Quản lý | `report` {total, days[], departments[], agents[], comments[]} | Mỗi dòng có số cuộc, được tiếp, bỏ hàng, lời nhắn, thời gian chờ và trả lời câu đầu trung bình, thời gian xử lý trung bình và lâu nhất (`avgHandleMs`, `maxHandleMs`, từ lúc nhận tới lúc kết thúc), số lần bị nhắc trả lời (`reminders`), điểm sao. Quản lý đã tiếp quản cuộc chat có dòng riêng "(quản lý)". Nút "Xuất CSV" trên màn Báo cáo tạo file ngay ở trình duyệt (`helpers/reportToCsv`) |
| `audit`, `blocked_customers` | Quản lý | `items[]` | Nhật ký thao tác; khách đang bị chặn |
| `saved` | Quản lý | `kind`, `message` | Đã lưu xong một form ở mục Nhân viên hoặc Cài đặt |
| `login_error` | Người đăng nhập | `message` | Sai tài khoản/mật khẩu (sai 5 lần thì bị ngắt) |
| `resume_failed` | Cả hai | — | Token không hợp lệ hoặc hết hạn |
| `session_start` | Nhân viên | `session` {id, customerName, issue, customerOnline, seenByCustomer, seenByAgent, messages[]} | Được phân/chuyển một khách mới |
| `session_removed` | Nhân viên | `sessionId`, `reason` | Phiên đã được chuyển đi |
| `session_ended` | Nhân viên | `sessionId`, `by` | Phiên kết thúc |
| `message` | Hai phía của phiên, quản lý đang xem | `sessionId`, `message` {id, from, name, text, ts, cid, `attachment`?, `internal`?} | Tin mới. `from` = customer/agent/system/manager. Tin có ảnh/video thì `text` rỗng và có `attachment` {id, kind: image/video, mime, size}. Tin nội bộ (`internal: true`, `from: manager`) chỉ gửi cho nhân viên phụ trách và quản lý |
| `typing` | Phía bên kia | `sessionId`, `typing` | Đang gõ |
| `presence` | Phía bên kia | `sessionId`, `online` | Bên kia online/offline |
| `queue` | Nhân viên, quản lý | `items[]` {sessionId, name, issue, department, since, online}; quản lý thêm `customer` (tên đăng nhập) | Hàng đợi của phòng mình; quản lý thì mọi phòng |
| `notes` | Nhân viên, quản lý | `items[]` {id, department, name, contact, issue, text, ts} | Lời nhắn chưa xử lý của phòng mình; quản lý thì mọi phòng |
| `agents` | Nhân viên, quản lý | `agents[]` {username, name, department, online, paused, load, max}; quản lý thêm `disabled`, `ratingAvg`, `ratingCount` | Trạng thái nhân viên |
| `active_chats` | Quản lý | `items[]` {sessionId, customer, name, issue, department, agent, agentName, agentOnline} | Mọi cuộc chat đang diễn ra, không kèm nội dung tin nhắn |
| `chat_view` | Quản lý | `session` (như `session_start`) | Nội dung cuộc chat vừa mở xem |
| `agent_saved` | Quản lý | `username` | Đã thêm, khoá/mở khoá hoặc chỉnh số khách xong |
| `rated` | Khách | `sessionId`, `stars` | Đã ghi nhận đánh giá |
| `left` | Khách | — | Đã thoát, token không còn dùng được |
| `rate_limited` | Người gửi | `message` | Gửi quá nhanh, tin bị từ chối (client tự gửi lại) |
| `logged_out` | Nhân viên, quản lý | `message` nếu bị khoá | Đã đăng xuất |
| `error` | Người gửi | `message` | Lỗi: JSON hỏng, thiếu quyền, tin quá dài... |
| `seen` | Phía bên kia | `sessionId`, `upTo` | Bên kia đã đọc tới tin `upTo`, hiện "Đã xem" |
| `message_changed` | Hai bên, quản lý đang xem | `sessionId`, `message` (đủ các trường, có thể có `reactions` {customer, agent}, `recalled`) | Tin cũ vừa đổi, thay tin cùng mã |
| `pinned` | Hai bên, quản lý đang xem | `sessionId`, `messageId` | Đổi tin ghim, 0 là không ghim |
| `customer_history` | Nhân viên, quản lý | `sessionId`, `sessions[]` {id, createdAt, departmentName, open, messages} | Các cuộc chat khác của khách, cũ trước mới sau |
| `monitor` | Quản lý đang xem | `server`, `history[]` (60 giây), `connections[]`, `frames[]` (100 frame) | Số liệu mạng, mỗi giây một lần, chỉ có phần đầu của frame |
| `profile_saved` | Chính người đó | `profile` {username, name, phone, email, avatar} | Đã lưu profile / đổi, bỏ ảnh |
| `password_changed` | Chính người đó | `token` | Đổi mật khẩu xong, kèm token mới (token cũ hết dùng) |
| `customer_profile` | Nhân viên đang chat với khách | `sessionId`, `customerName`, `customerAvatar`, `customerPhone`, `customerEmail` | Khách vừa đổi profile |
| `announcements` | Nhân viên | `items[]` {id, fromName, text, ts, read} | Thông báo của mình, mới trước (lúc đăng nhập, có thông báo mới, vừa bấm đã đọc) |
| `sent_announcements` | Quản lý | `items[]` {id, fromName, targetLabel, text, ts, total, readNames, unreadNames} | Thông báo đã gửi, ai đã đọc, ai chưa |
| `reply_reminder` | Nhân viên phụ trách | `sessionId`, `customerName`, `minutes` | Khách nhắn mà chưa được trả lời quá `Config.replyRemindMs` (mặc định 3 phút) |
| `reply_overdue` | Quản lý | `sessionId`, `customerName`, `agentName`, `minutes` | Quá `Config.replyEscalateMs` (mặc định 10 phút) vẫn chưa trả lời; dòng trong `active_chats` có `overdue: true` |
| `faqs` | Quản lý | `items[]` {id, keywords, answer} | Câu hỏi thường gặp của bot (lúc đăng nhập và sau khi sửa) |
| `pong` | Người gửi | — | Trả lời `ping` |

### Profile và ảnh đại diện

Bấm vào ảnh đại diện của mình (thanh dọc bên trái ở màn nhân viên/quản lý, góc trên bên phải ở màn khách) để mở hộp profile:
đổi ảnh (JPG, PNG, GIF, WEBP ≤ 2 MB), họ tên, số điện thoại, email, mật khẩu. Ba vai trò dùng chung một hộp.

| Thông tin | Ai thấy |
|---|---|
| Ảnh đại diện | Chính mình và quản lý; nhân viên thấy ảnh đồng nghiệp và ảnh khách đã từng do mình phụ trách; khách thấy ảnh nhân viên đã từng phụ trách mình. Server kiểm tra mỗi lần mở ảnh, người khác nhận 404 |
| Số điện thoại, email của khách | Nhân viên đang chat với khách đó (hiện dưới vấn đề ở đầu khung chat) và quản lý |
| Số điện thoại, email của nhân viên | Chỉ quản lý (mục Nhân viên) |

Đổi mật khẩu thì server cấp token mới cho trang đang mở; máy khác còn giữ token cũ sẽ phải đăng nhập lại.
Đổi tên thì các cuộc chat đang mở hiện tên mới ngay; tin nhắn cũ vẫn giữ tên lúc gửi.

### Bot trả lời câu hỏi thường gặp

Khách đang chờ (chưa có nhân viên nhận) mà nhắn có một cụm từ khóa quản lý đã soạn thì "Trợ lý tự động" trả lời ngay
(`message` có `from: bot`). Cách khớp (`services/FaqMatcher`): bỏ dấu, viết thường, chỉ giữ chữ và số, rồi xem tin có chứa trọn
một cụm từ khóa không; nhiều câu cùng khớp thì lấy câu có cụm dài nhất (cụ thể hơn). Mỗi câu chỉ trả lời một lần trong một phiên;
nhân viên đã nhận khách thì bot im; lúc khách vào mà có nhân viên rảnh nhận ngay thì bot không chen vào. Không cần Internet.

### Không mất, không trùng tin khi kết nối lại

1. Mỗi tin có `id` tăng dần theo phiên (do server cấp) và `cid` do client cấp.
2. Tin client gửi được giữ trong **outbox** (localStorage/sessionStorage) cho tới khi server gửi lại tin có cùng `cid`.
3. Khi kết nối lại, client gửi `resume`. Server trả **toàn bộ lịch sử**, client vẽ lại từ đầu, bỏ khỏi outbox các tin đã có
   `cid` trong lịch sử, rồi gửi lại những tin còn lại.
4. Server bỏ qua tin có `cid` đã gặp, nên một tin gửi lại hai lần cũng chỉ được lưu một lần. Phía client cũng bỏ qua tin có `id` đã vẽ.

### Gửi ảnh, video (HTTP)

Tin WebSocket tối đa 64 KB, còn video tới 25 MB, nên file đi bằng **HTTP** trên cùng cổng 8080. Người dùng bấm nút kẹp giấy,
thấy thanh phần trăm, gửi xong thì ảnh hiện ngay trong khung chat của cả hai bên (qua tin `message` có `attachment` như trên).

| Yêu cầu | Header | Trả về |
|---|---|---|
| `POST /upload?session=<mã phiên>`, phần thân là nội dung file | `Authorization: Bearer <token>`, `Content-Type` (loại file), `Content-Length`, `X-Client-Id` (mã tin, để gửi lại không bị trùng) | `200 {"ok": true, "fileId", "messageId"}`; gửi trùng thì `{"ok": true, "duplicate": true}` |
| `GET /files/<mã file>` | `Authorization: Bearer <token>` | Nội dung file, `Content-Type` là loại thật đã kiểm tra (cả ảnh trong chat lẫn ảnh đại diện) |
| `POST /avatar`, phần thân là ảnh | `Authorization`, `Content-Type`, `Content-Length` | `200 {"ok": true, "avatar": "<mã file>"}`; ảnh cũ bị xóa; server gửi thêm `profile_saved` qua WebSocket |

Lỗi trả JSON `{"error": "câu báo lỗi"}` kèm mã: 401 chưa đăng nhập/token sai · 403 sai vai trò, không phải phiên của mình, phiên đã kết thúc ·
404 không có file hoặc không được xem (cùng một câu, để không dò được mã file) · 411 thiếu `Content-Length` · 413 quá lớn ·
415 sai loại hoặc nội dung không đúng loại · 429 gửi quá 10 file/phút.

Ai gửi, ai xem: khách và nhân viên đang phụ trách gửi được; khách chủ phiên, nhân viên phụ trách và quản lý xem được.
Loại cho phép: ảnh JPG, PNG, GIF, WEBP ≤ 5 MB; video MP4, WEBM ≤ 25 MB (số chỉnh ở `configs/Config`).

Vì sao token đi ở header mà không đặt lên URL: URL hay bị lưu vào lịch sử trình duyệt và log. Thẻ `<img>` không tự gửi header được,
nên giao diện tải file bằng `fetch` (kèm token) rồi hiện qua địa chỉ `blob:` trong bộ nhớ; CSP của trang cho phép `blob:` ở `img-src`, `media-src`.
Video chỉ tải khi người xem bấm "Xem video", để mở lại cuộc chat cũ không phải tải hàng chục MB.

Khách chọn file ngay ở màn nhập vấn đề (lúc chưa có phiên): giao diện gửi `customer_join` trước, chữ đang gõ dở làm vấn đề
(chưa gõ gì thì vấn đề là "📷 Ảnh" hoặc "🎬 Video"), nhận `joined` rồi mới gửi file vào phiên vừa tạo. Server không cần lệnh mới.

## 5. Chi tiết tầng mạng (RFC 6455)

- **Bắt tay** (`WebSocketHandshake`): kiểm tra `GET /ws`, `Upgrade: websocket`, `Connection: Upgrade`,
  `Sec-WebSocket-Version: 13` (sai thì trả 426), key base64 dài 16 byte.
  Trả `101 Switching Protocols` với `Sec-WebSocket-Accept = base64(SHA-1(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))`.
- **Giải mã frame** (`WebSocketConnection.readLoop`): FIN/RSV/opcode; độ dài 7 bit, 16 bit (126) hoặc 64 bit (127);
  frame từ client **bắt buộc có mask**, payload được XOR với `key[i % 4]`.
- **Phân mảnh**: frame đầu có FIN=0, sau đó là các frame continuation (opcode 0) cho tới khi FIN=1. Control frame (ping)
  được phép chen giữa các mảnh.
- **Ping/Pong/Close**: nhận PING thì trả PONG cùng payload; nhận CLOSE thì đáp CLOSE cùng mã rồi đóng.
  Server tự ping mỗi 5 s, nội dung là giờ gửi để đo RTT (mục 6); kết nối im lặng quá 30 s bị coi là chết. Trình duyệt không nhìn thấy ping ở tầng frame,
  nên client còn gửi `{"type":"ping"}` ở tầng ứng dụng để tự phát hiện mất mạng.
- **Giới hạn và mã đóng**: frame hoặc message > 64 KB → 1009 (kiểm tra *trước khi* cấp phát bộ nhớ); thiếu mask,
  RSV ≠ 0 hoặc control frame sai → 1002; UTF-8 sai → 1007; frame nhị phân → 1003; header HTTP > 8 KB thì bị từ chối;
  tối đa 500 kết nối đồng thời.

## 6. Giám sát mạng (quản lý, mục **Mạng**)

Đăng nhập `ql1`, bấm biểu tượng sóng ở cột trái. Số liệu cập nhật mỗi giây:

| Khu vực | Nội dung |
|---|---|
| Hàng số | Số kết nối, số luồng Java, tổng byte vào/ra, thời gian đã chạy |
| Biểu đồ | Frame nhận vào, gửi ra mỗi giây trong 60 giây gần nhất, tự vẽ bằng SVG |
| Kết nối đang mở | Ai, IP và cổng, **RTT**, đã nối bao lâu, số frame và byte, hàng chờ gửi |
| 100 frame gần nhất | Giờ, chiều, loại (TEXT/PING/PONG...), FIN, mask, độ dài. **Không có nội dung tin nhắn** |

**Đo RTT.** Server gửi PING mang 8 byte giờ gửi. RFC 6455 bắt trình duyệt trả PONG đúng nội dung đó, nên
`RTT = giờ hiện tại − giờ trong PONG`. PONG lạ không khớp thì bỏ qua.

## 7. Đã gửi, Đã xem

- Tin cuối cùng của mình hiện **Đã gửi** khi server đã nhận, **Đã xem** khi bên kia đọc tới.
- Chỉ tính là đã xem khi cuộc chat đang mở **và** tab đang hiện. Thu nhỏ trình duyệt thì vẫn là "Đã gửi".
- Mốc đã xem lưu trong `db.json`, nên tải lại trang hay bật lại server vẫn đúng.

## 8. Thử tải

Mỗi mức bật một server riêng, mở N kết nối WebSocket: cứ 1 nhân viên chat với 3 khách. Mỗi khách gửi 1 tin/giây, nhân viên trả lời ngay.
Trong tin có ghi giờ gửi, bên kia nhận được thì trừ ra độ trễ. "Mất" là số tin đã gửi mà bên kia không nhận.
Mỗi khách chỉ gửi 1 tin/giây vì server chặn ai gửi quá 5 tin/giây, mà một nhân viên phải trả lời 3 khách.

Kết quả đo ngày 25/12/2026, mỗi mức 10 giây (`loadtest_ketqua.csv`):

| Kết nối | NV / Khách | Đã gửi | Đã nhận | Mất | Lỗi | TB (ms) | p50 | p95 | p99 |
|---|---|---|---|---|---|---|---|---|---|
| 50 | 13 / 37 | 740 | 740 | 0 | 0 | 0,64 | 0,58 | 1,23 | 1,74 |
| 100 | 25 / 75 | 1 500 | 1 500 | 0 | 0 | 0,43 | 0,39 | 0,77 | 1,26 |
| 200 | 50 / 150 | 3 002 | 3 002 | 0 | 0 | 0,44 | 0,34 | 0,77 | 3,78 |
| 400 | 100 / 300 | 5 999 | 5 999 | 0 | 0 | 0,50 | 0,35 | 0,77 | 5,62 |

p95 = 0,77 ms nghĩa là 95% số tin tới nơi trong 0,77 ms. p99 tăng khi đông người, một phần có thể do server phải chụp cả `db.json` trong khoá, chưa đo riêng.
Máy đo: AMD Ryzen 7 6800H, RAM 16 GB, Windows 11, Java 17. **Client và server chạy cùng một máy**, nên chưa tính độ trễ mạng thật.

## 9. Bảo mật cơ bản

| Nội dung | Cách làm |
|---|---|
| Mật khẩu | PBKDF2-HMAC-SHA256, 120 000 vòng, salt 16 byte ngẫu nhiên; so sánh bằng `MessageDigest.isEqual` (thời gian hằng số) |
| Chuẩn hóa dữ liệu | `controllers/Input` làm sạch mọi trường trước khi vào service: cắt khoảng trắng, bỏ ký tự ẩn, gộp dấu tiếng Việt về một kiểu, kiểm tra độ dài |
| Session token | 192 bit từ `SecureRandom`; token nhân viên chỉ nằm trong RAM |
| XSS | React tự escape mọi nội dung hiển thị, không dùng `dangerouslySetInnerHTML`; thêm header CSP `default-src 'self'` |
| Path traversal | Giải mã URL, `normalize()`, kiểm tra `startsWith(webRoot)` và `toRealPath()` (chặn cả symlink) |
| Giới hạn | Tin ≤ 2000 ký tự, tên ≤ 50, vấn đề ≤ 300, JSON lồng ≤ 32 cấp, frame ≤ 64 KB |
| Phân quyền | 3 vai trò, server kiểm tra ở từng lệnh, xem bảng bên dưới |
| Dò mật khẩu | Sai 5 lần (cùng tài khoản + IP) thì chờ 5 phút, nối lại cũng vậy; username không tồn tại vẫn băm một lần để thời gian phản hồi như nhau |
| Token khách | Hết hạn sau 24 giờ không hoạt động; bấm Thoát thì thu hồi ngay |
| Chống spam | 5 tin/giây, dồn tối đa 20; cố gửi tiếp thì bị ngắt |
| Log | Không in mật khẩu, token hay nội dung tin nhắn; chỉ in kết nối mới, cảnh báo và lỗi |
| File tải lên | Kiểm tra loại và dung lượng **trước** khi nhận (dựa vào `Content-Length`); nhận từng khúc 64 KB vào file tạm, không đọc quá `Content-Length`; xem **byte đầu file** (magic number) để biết loại thật, trang web đổi đuôi thành `.png` bị chặn; tên file trên đĩa là mã ngẫu nhiên 32 ký tự, không dùng tên người dùng đặt nên không chèn được `../`; trả file kèm `nosniff` và CSP `default-src 'none'; sandbox`; tối đa 10 file/phút mỗi người |

### Phân quyền

Vai trò lấy từ tài khoản ở server, trình duyệt tự khai gì cũng không tính. Mỗi lệnh khai báo ai được gọi ngay trong `routes/`.

| Việc | Khách | Nhân viên | Quản lý |
|---|---|---|---|
| Chọn phòng, vào hàng đợi, để lại lời nhắn, chấm sao | Có | Không | Không |
| Xem lại chat cũ | Của chính mình | Mọi phòng, của khách mình đang phụ trách; hết phụ trách là hết xem | Của khách trong cuộc đang mở xem |
| Nhắn tin, đã xem, kết thúc, thả cảm xúc, gửi ảnh | Cuộc của mình | Khách mình đang phụ trách | Chỉ cuộc mình đã tiếp quản |
| Nhắn riêng cho nhân viên (tin nội bộ) | Không, cũng không thấy | Thấy, ở cuộc mình phụ trách | Có, ở cuộc đang diễn ra |
| Tiếp quản cuộc chat | Không | Không | Có |
| Gửi thông báo cho nhân viên | Không | Nhận, bấm "Đã đọc" | Gửi, xem ai đã đọc |
| Câu hỏi thường gặp cho bot | Được bot trả lời lúc đang chờ | Không | Soạn |
| Thả cảm xúc, trả lời, ghim | Cuộc của mình (chưa kết thúc) | Khách mình đang phụ trách | Không |
| Thu hồi tin | Tin của mình, trong 24 giờ | Tin của mình, từ lúc nhận khách, trong 24 giờ | Không |
| Gỡ tin vi phạm | Không | Không | Tin của bất kỳ ai |
| Gửi ảnh, video | Cuộc của mình (chưa kết thúc) | Khách mình đang phụ trách | Không |
| Xem ảnh, video đã gửi | Cuộc của mình, kể cả đã kết thúc | Khách mình đang phụ trách, kể cả ở cuộc cũ | Mọi cuộc |
| Sửa profile, đổi mật khẩu, đổi ảnh đại diện | Của mình | Của mình | Của mình |
| Xem ảnh đại diện | Nhân viên từng phụ trách mình | Đồng nghiệp, khách từng phụ trách | Mọi người |
| Xem số điện thoại, email | — | Khách đang chat với mình | Mọi người |
| Chọn khách trong hàng đợi | Không | Khách đang chờ ở phòng mình | Không |
| Chuyển khách | Không | Khách mình đang phụ trách | Khách của bất kỳ ai |
| Tạm nghỉ | Không | Có | Không |
| Hàng đợi, lời nhắn | Không | Phòng mình | Mọi phòng |
| Xem cuộc chat của người khác | Không | Không | Có, khi đang diễn ra |
| Thêm, khóa nhân viên; chỉnh số khách tối đa; xem điểm sao | Không | Không | Có |
| Sửa nhân viên, đặt lại mật khẩu cho nhân viên | Không | Không | Có, trừ tài khoản quản lý |
| Tra cứu chat đã kết thúc, báo cáo, nhật ký thao tác | Không | Không | Có |
| Phòng ban, giờ làm việc, chặn khách | Không | Không | Có |
| Câu trả lời mẫu | Không | Dùng | Soạn |
| Giám sát mạng | Không | Không | Có |

Chặn hai lớp: `middlewares/Auth` hỏi "vai trò này được dùng lệnh này không", service hỏi tiếp "cuộc chat này có phải của bạn không".
Test 29 thử mọi lệnh với mọi vai trò; thêm lệnh mới mà quên khai báo quyền trong test là test trượt.
Nhân viên vừa được đặt lại mật khẩu chỉ gọi được `password_change` và `logout` (`Auth.beforePasswordChange`, `Auth.staffLeaving`).
Quản lý qua được `Auth.chatMember` (vì có thể đã tiếp quản), nhưng `SessionService.findForUser` chỉ cho đúng cuộc có `agent` là mình: chưa tiếp quản thì vẫn chỉ xem (test 45).
Tin nội bộ nằm ở danh sách riêng `internalMessages`, không trộn vào `messages`; view của khách chỉ đọc `messages` nên không thể lộ (test 45 thử cả lúc tải lại trang, lịch sử, bật lại server).
Hai đường HTTP `/upload`, `/files/` khai báo quyền trong `routes/MediaRoutes` (qua `middlewares/TokenAuth`), test 32 thử với cả 3 vai trò và người lạ.

Chi tiết từng lỗi đã sửa nằm trong `docs/security/`, mỗi lỗi một file.

## 10. Tổ chức source code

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
  models/         dữ liệu: RAM + data/db.json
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
| `net/NetStats`, `ConnectionStats`, `FrameRecord` | Đếm frame, byte, đo RTT cho mục Mạng |
| `test/LoadTest` | Công cụ thử tải: server riêng, dữ liệu tạm, đo độ trễ, xuất CSV |
| `test/ChatTest` | Kiểm thử tích hợp bằng `java.net.http.WebSocket` và socket thô |

**Thêm một chức năng mới:** thêm một dòng `router.on("type", ...)` trong `routes/`, rồi viết hàm ở controller và service.

### Quy tắc phân công

- Mỗi phòng ban một hàng đợi. Khách mới vào **cuối** hàng của phòng đã chọn. Mỗi khi có thay đổi (khách mới, nhân viên online, phiên kết thúc, chuyển phiên),
  server lấy khách **đầu** hàng đợi giao cho nhân viên **online, không tạm nghỉ** của phòng đó đang có **ít phiên nhất** (tối đa 3, quản lý chỉnh riêng từng người được).
  Ai cũng đủ khách thì nhân viên bấm thẳng vào khách đang chờ để nhận thêm, không phải đóng cuộc chat nào.
  Bằng số phiên thì giao cho người **lâu nhất chưa nhắn tin** (`lastActiveAt`, cập nhật khi nhân viên gửi tin hoặc nhận khách).
- Nhân viên tạm nghỉ không được giao thêm khách, kể cả do đồng nghiệp chuyển hay quản lý giao. Cả phòng đều nghỉ thì khách thấy
  phòng chưa có ai trực và để lại lời nhắn được. Đăng xuất là hết trạng thái nghỉ; rớt mạng thì vẫn giữ.
- Khách đang chờ mà mất mạng vẫn giữ chỗ, nhưng chưa được giao cho ai. Vắng quá 3 phút thì bị loại khỏi hàng.
- Nhân viên mất kết nối: các phiên được giữ nguyên trong 30 s; khách thấy "nhân viên tạm offline".
  Quá 30 s thì các khách đó được đưa lên **đầu** hàng đợi (giữ thứ tự) và phân lại.
- Sau khi server khởi động lại: phiên đang chat chờ nhân viên cũ đăng nhập lại trong 30 s, quá hạn thì lên đầu hàng đợi;
  khách dùng token cũ để vào lại phiên. Nhân viên phải đăng nhập lại vì token nhân viên không lưu ra đĩa.

## 11. Kịch bản demo gợi ý (2 máy, khoảng 5 phút)

1. Máy A: `./run.sh`, chỉ cho giảng viên log khởi động và địa chỉ LAN.
2. Máy A: `/login`, đăng nhập `nv1`; cửa sổ ẩn danh đăng nhập `nv2`.
3. Máy B (và điện thoại nếu có): mở `http://<IP-A>:8080/`, chọn phòng, bấm **Vào chat**, đăng ký tài khoản. Trên log máy A, chỉ dòng
   `Có kết nối mới từ máy <IP-máy-B>`.
4. Cửa sổ khác: đăng nhập `ql1`, mở mục **Mạng**. Chỉ IP và RTT của máy B, so với kết nối từ chính máy A.
   Chat hai chiều giữa máy A và máy B; chỉ "đang gõ", "Đã gửi" đổi thành "Đã xem", giờ gửi và số tin chưa đọc trên tab nhân viên.
5. Chuyển khách từ nv1 sang nv2.
6. Tắt Wi-Fi máy B 10 giây rồi bật lại: khách tự kết nối lại, lịch sử còn nguyên. (Hoặc `Ctrl+C` server rồi chạy lại.)
7. Kết thúc phiên, chấm sao trên máy B, mở `data/db.json` trên máy A, tìm bảng `ratings`.
8. Gửi ảnh từ máy B (điện thoại chụp màn hình là có ảnh): bên nhân viên ảnh hiện ngay; thử đổi đuôi một file `.txt` thành `.png` rồi gửi để thấy server chặn.
9. Bấm ảnh đại diện để mở profile: đổi ảnh bên khách thì bên nhân viên thấy ngay; nhập số điện thoại thì nhân viên thấy dưới vấn đề.
10. `./test.sh`: 44 test tự động.

## 12. Hướng phát triển

- Gửi file khác ảnh/video (PDF, Word); tạo ảnh thu nhỏ để danh sách tải nhanh hơn.
- Tua video bằng HTTP Range để xem video lớn mà không phải tải hết trước.
- Dọn file của các phiên rất cũ, đặt hạn mức dung lượng cho mỗi khách.
- Chatbot trả lời tự động khi chưa có nhân viên.
- Mã hoá TLS (HTTPS/WSS).
- Lưu trữ bằng cơ sở dữ liệu thay cho file JSON.
- Một nhân viên thuộc nhiều phòng; khách tự lấy lại mật khẩu.
- Khách bị chặn vẫn đăng ký được tài khoản khác: giới hạn số tài khoản mới theo địa chỉ IP.
- Dùng NIO/`Selector` hoặc virtual thread (JDK 21) để phục vụ hàng chục nghìn kết nối.
- Kiểm tra header `Origin`.
- Thử tải từ máy khác qua LAN để có cả độ trễ mạng thật.
