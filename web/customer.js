'use strict';
// Trang khách hàng.
// Token phiên lưu trong localStorage -> tải lại trang / mất mạng vẫn quay lại đúng phiên.
// Tin chưa được server xác nhận nằm trong "outbox" (cũng lưu localStorage) và được gửi lại khi kết nối lại;
// mỗi tin có cid riêng nên server bỏ qua bản trùng -> không mất, không trùng.

const $ = (id) => document.getElementById(id);
let token = localStorage.getItem('cs_token');
let outbox = JSON.parse(localStorage.getItem('cs_outbox') || '[]');
let pendingJoin = null;
let session = null;          // trạng thái phiên hiện tại
let seenIds = new Set();     // id tin đã vẽ (chống vẽ trùng)
let typingTimer = null;
let chosenStars = 0;
let maxOtherId = 0;          // id lớn nhất trong các tin của nhân viên/hệ thống
let reportedSeen = 0;        // đã báo server "đã xem đến" id nào

const sock = new ChatSocket({
  open() {
    setConn(true);
    if (token) sock.send({ type: 'resume', token });
    else if (pendingJoin) sock.send(pendingJoin);
    else show('join');
  },
  close() { setConn(false); },
  message: handle
});

function handle(m) {
  switch (m.type) {
    case 'joined':
      token = m.token;
      localStorage.setItem('cs_token', token);
      pendingJoin = null;
      loadSession(m.session);
      break;
    case 'state':
      loadSession(m.session);
      break;
    case 'resume_failed':
      clearLocal();
      show('join');
      break;
    case 'status':
      if (session) { Object.assign(session, m); updateHeader(); }
      break;
    case 'message':
      onMessage(m.message);
      break;
    case 'typing':
      showTyping(m.typing);
      break;
    case 'seen':
      // Nhân viên đã xem đến tin upTo -> cập nhật ✓✓ cho tin của mình
      if (session && m.by === 'agent') {
        session.seenByAgent = Math.max(session.seenByAgent || 0, m.upTo);
        updateReceipts($('messages'), session.seenByAgent);
      }
      break;
    case 'presence':
      if (session) { session.agentOnline = m.online; updateHeader(); }
      break;
    case 'rated':
      if (session) { session.rating = m.stars; updateHeader(); }
      break;
    case 'error':
      if (!session) { $('joinErr').textContent = m.message; $('joinBtn').disabled = false; }
      else banner(m.message);
      break;
  }
}

/** Nhận toàn bộ trạng thái (khi vào mới hoặc kết nối lại): vẽ lại lịch sử từ đầu. */
function loadSession(s) {
  session = s;
  show('chat');
  $('messages').textContent = '';
  seenIds = new Set();
  maxOtherId = 0;
  reportedSeen = s.seenByCustomer || 0; // server nhớ giá trị cũ -> không báo lại
  const cidsInHistory = new Set();
  for (const msg of s.messages) {
    drawMessage(msg);
    if (msg.cid) cidsInHistory.add(msg.cid);
  }
  // Tin trong outbox mà server đã có -> bỏ; còn lại -> vẽ dạng "đang gửi" và gửi lại
  outbox = outbox.filter((o) => !cidsInHistory.has(o.cid));
  saveOutbox();
  for (const o of outbox) {
    drawPending(o);
    sock.send({ type: 'msg', text: o.text, cid: o.cid });
  }
  updateHeader();
  reportSeen();
}

/**
 * Báo server "đã xem đến tin X" — chỉ khi đang ở khung chat và tab đang hiển thị,
 * và chỉ khi có tin mới của phía bên kia (giá trị chỉ tăng).
 */
function reportSeen() {
  if (!session || !tabVisible() || $('chatView').classList.contains('hidden')) return;
  if (maxOtherId > reportedSeen && sock.send({ type: 'seen', upTo: maxOtherId })) reportedSeen = maxOtherId;
}

document.addEventListener('visibilitychange', reportSeen);
window.addEventListener('focus', reportSeen);

function onMessage(msg) {
  if (msg.cid) {
    const p = document.getElementById('p-' + msg.cid);
    if (p) p.remove();
    outbox = outbox.filter((o) => o.cid !== msg.cid);
    saveOutbox();
  }
  if (msg.from === 'agent') showTyping(false);
  drawMessage(msg);
  reportSeen();
}

function drawMessage(msg) {
  if (seenIds.has(msg.id)) return;
  seenIds.add(msg.id);
  if (msg.from !== 'customer') maxOtherId = Math.max(maxOtherId, msg.id);
  appendNode(renderMessage(msg, msg.from === 'customer', session ? session.seenByAgent : 0));
}

function drawPending(o) {
  const node = renderMessage({ from: 'customer', text: o.text, pending: true }, true);
  node.id = 'p-' + o.cid;
  appendNode(node);
}

function appendNode(node) {
  const box = $('messages');
  const atBottom = box.scrollHeight - box.scrollTop - box.clientHeight < 80;
  box.appendChild(node);
  if (atBottom || node.classList.contains('mine')) box.scrollTop = box.scrollHeight;
}

function updateHeader() {
  if (!session) return;
  const st = session.status;
  const ended = st === 'ended';
  if (st === 'waiting') {
    $('headTitle').textContent = 'Đang chờ nhân viên…';
    $('headSub').textContent = session.position > 0
      ? 'Vị trí của bạn trong hàng đợi: ' + session.position
      : 'Đang xếp hàng';
  } else if (st === 'active') {
    $('headTitle').textContent = 'Đang chat với ' + (session.agentName || 'nhân viên');
    $('headSub').textContent = session.agentOnline ? '● Nhân viên đang online' : '○ Nhân viên tạm offline';
  } else {
    $('headTitle').textContent = 'Phiên chat đã kết thúc';
    $('headSub').textContent = 'Cảm ơn bạn đã liên hệ.';
  }
  $('endBtn').classList.toggle('hidden', ended);
  $('composer').classList.toggle('hidden', ended);
  $('ratingBox').classList.toggle('hidden', !ended);
  if (ended) {
    $('rateAsk').classList.toggle('hidden', session.rating > 0);
    $('rateDone').classList.toggle('hidden', !(session.rating > 0));
    $('rateDoneText').textContent = 'Bạn đã đánh giá ' + session.rating + '★. Cảm ơn bạn!';
  }
}

function showTyping(on) {
  clearTimeout(typingTimer);
  $('typing').textContent = on ? (session && session.agentName ? session.agentName : 'Nhân viên') + ' đang gõ…' : '';
  if (on) typingTimer = setTimeout(() => { $('typing').textContent = ''; }, 5000);
}

function setConn(ok) {
  $('conn').textContent = ok ? 'Đã kết nối' : 'Mất kết nối – đang thử lại…';
  $('conn').classList.toggle('off', !ok);
}

function banner(text) {
  const b = $('banner');
  b.textContent = text;
  b.classList.remove('hidden');
  setTimeout(() => b.classList.add('hidden'), 4000);
}

function show(view) {
  $('joinView').classList.toggle('hidden', view !== 'join');
  $('chatView').classList.toggle('hidden', view !== 'chat');
}

function saveOutbox() { localStorage.setItem('cs_outbox', JSON.stringify(outbox)); }

function clearLocal() {
  token = null;
  session = null;
  outbox = [];
  localStorage.removeItem('cs_token');
  localStorage.removeItem('cs_outbox');
}

// ===== Sự kiện giao diện =====

$('joinForm').addEventListener('submit', (e) => {
  e.preventDefault();
  const name = $('name').value.trim(), issue = $('issue').value.trim();
  if (!name || !issue) { $('joinErr').textContent = 'Vui lòng nhập đủ thông tin.'; return; }
  $('joinErr').textContent = '';
  $('joinBtn').disabled = true;
  pendingJoin = { type: 'customer_join', name, issue };
  if (!sock.send(pendingJoin)) $('joinErr').textContent = 'Đang kết nối tới server…';
});

const typingNotifier = makeTypingNotifier((on) => sock.send({ type: 'typing', typing: on }));

function sendCurrent() {
  const text = $('input').value;
  if (!text.trim()) return;
  if (text.length > 2000) { banner('Tin nhắn tối đa 2000 ký tự'); return; }
  const o = { cid: newCid(), text };
  outbox.push(o);
  saveOutbox();
  drawPending(o);
  sock.send({ type: 'msg', text, cid: o.cid }); // nếu đang mất mạng, sẽ gửi lại khi kết nối lại
  $('input').value = '';
  typingNotifier.stop();
}

$('composer').addEventListener('submit', (e) => { e.preventDefault(); sendCurrent(); });
$('input').addEventListener('keydown', (e) => {
  if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendCurrent(); }
});
$('input').addEventListener('input', () => { if (session && session.status === 'active') typingNotifier.poke(); });

$('endBtn').addEventListener('click', () => {
  if (confirm('Bạn muốn kết thúc phiên chat?')) sock.send({ type: 'end_session' });
});

// Chấm sao
for (let i = 1; i <= 5; i++) {
  const b = el('button', '', '★');
  b.type = 'button';
  b.title = i + ' sao';
  b.addEventListener('click', () => {
    chosenStars = i;
    [...$('stars').children].forEach((x, k) => x.classList.toggle('on', k < i));
    $('rateBtn').disabled = false;
  });
  $('stars').appendChild(b);
}
$('rateBtn').addEventListener('click', () => {
  if (chosenStars) sock.send({ type: 'rate', stars: chosenStars, comment: $('rateComment').value });
});
$('newBtn').addEventListener('click', () => {
  clearLocal();
  location.reload();
});

if (!token) show('join');
