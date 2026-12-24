'use strict';
// Trang nhân viên: chat với nhiều khách cùng lúc, đếm tin chưa đọc, chuyển khách, kết thúc phiên.
// Token đăng nhập lưu trong sessionStorage (mất khi đóng tab) để tự kết nối lại khi rớt mạng.

const $ = (id) => document.getElementById(id);
let token = sessionStorage.getItem('ag_token');
let outbox = JSON.parse(sessionStorage.getItem('ag_outbox') || '[]'); // [{sid, cid, text}]
let me = null;
let maxSessions = 3;
const sessions = new Map();   // sid -> {id, customerName, issue, customerOnline, messages, seen, unread, closed, note, typing}
let current = null;
let agentsList = [];
let typingTimer = null;

const sock = new ChatSocket({
  open() {
    setConn(true);
    if (token) sock.send({ type: 'resume', token });
  },
  close() { setConn(false); },
  message: handle
});

function handle(m) {
  switch (m.type) {
    case 'login_ok': onLogin(m); break;
    case 'login_error':
      $('loginErr').textContent = m.message;
      $('loginBtn').disabled = false;
      break;
    case 'resume_failed':
      token = null;
      sessionStorage.removeItem('ag_token');
      show('login');
      break;
    case 'session_start': {
      const s = addSession(m.session);
      if (m.note) s.note = m.note;
      if (!current) select(s.id); else renderList();
      if (current === s.id) renderChat();
      break;
    }
    case 'message': onMessage(m.sessionId, m.message); break;
    case 'typing': {
      const s = sessions.get(m.sessionId);
      if (s) { s.typing = m.typing; if (current === s.id) showTyping(); }
      break;
    }
    case 'seen': {
      const s = sessions.get(m.sessionId);
      if (s && m.by === 'customer') {
        s.seenByCustomer = Math.max(s.seenByCustomer, m.upTo);
        if (current === s.id) updateReceipts($('messages'), s.seenByCustomer);
      }
      break;
    }
    case 'presence': {
      const s = sessions.get(m.sessionId);
      if (s) { s.customerOnline = m.online; renderList(); if (current === s.id) renderHeader(); }
      break;
    }
    case 'session_ended': {
      const s = sessions.get(m.sessionId);
      if (s) { s.closed = 'Phiên đã kết thúc bởi ' + m.by; renderList(); if (current === s.id) renderChat(); }
      break;
    }
    case 'session_removed': {
      const s = sessions.get(m.sessionId);
      if (s) { s.closed = m.reason; renderList(); if (current === s.id) renderChat(); }
      break;
    }
    case 'queue': renderQueue(m.items); break;
    case 'agents': agentsList = m.agents; renderAgents(); break;
    case 'logged_out':
      token = null;
      sessionStorage.removeItem('ag_token');
      location.reload();
      break;
    case 'error':
      if (!me) { $('loginErr').textContent = m.message; $('loginBtn').disabled = false; }
      else banner(m.message);
      break;
  }
}

function onLogin(m) {
  token = m.token;
  sessionStorage.setItem('ag_token', token);
  me = { username: m.username, name: m.name };
  maxSessions = m.maxSessions;
  $('meName').textContent = m.name;
  show('desk');
  // Đồng bộ lại toàn bộ phiên đang mở từ server (vẽ lại lịch sử -> không mất/không trùng)
  const keep = new Map();
  for (const [sid, s] of sessions) if (s.closed) keep.set(sid, s);
  sessions.clear();
  for (const [sid, s] of keep) sessions.set(sid, s);
  const cids = new Set();
  for (const data of m.sessions) {
    const s = addSession(data);
    for (const msg of data.messages) if (msg.cid) cids.add(msg.cid);
  }
  // Gửi lại tin chưa được xác nhận
  outbox = outbox.filter((o) => !cids.has(o.cid) && sessions.has(o.sid) && !sessions.get(o.sid).closed);
  saveOutbox();
  for (const o of outbox) sock.send({ type: 'msg', sessionId: o.sid, text: o.text, cid: o.cid });
  if (current && !sessions.has(current)) current = null;
  if (!current && m.sessions.length) current = m.sessions[0].id;
  const cur = current && sessions.get(current);
  if (cur && tabVisible()) cur.unread = 0;
  renderList();
  renderChat();
  reportSeen(cur);
}

function addSession(data) {
  const s = {
    id: data.id, customerName: data.customerName, issue: data.issue, customerOnline: data.customerOnline,
    messages: [], seen: new Set(), unread: 0, closed: null, note: null, typing: false,
    seenByCustomer: data.seenByCustomer || 0, // khách đã xem đến tin nào (hiện ✓✓)
    seenByAgent: data.seenByAgent || 0        // mình đã báo xem đến tin nào (lưu ở server)
  };
  for (const msg of data.messages) {
    s.seen.add(msg.id);
    s.messages.push(msg);
    // Số tin chưa đọc tính từ mốc "đã xem" lưu ở server -> đăng nhập lại vẫn đúng
    if (msg.from === 'customer' && msg.id > s.seenByAgent) s.unread++;
  }
  sessions.set(s.id, s);
  return s;
}

function onMessage(sid, msg) {
  const s = sessions.get(sid);
  if (!s || s.seen.has(msg.id)) return; // id đã có -> bỏ (chống trùng)
  s.seen.add(msg.id);
  s.messages.push(msg);
  if (msg.cid) { outbox = outbox.filter((o) => o.cid !== msg.cid); saveOutbox(); }
  if (msg.from === 'customer') s.typing = false;
  if (current === sid) {
    const p = msg.cid && document.getElementById('p-' + msg.cid);
    if (p) p.remove();
    appendNode(renderMessage(msg, msg.from === 'agent', s.seenByCustomer));
    showTyping();
    if (msg.from === 'customer' && !tabVisible()) s.unread++;
  } else if (msg.from === 'customer') {
    s.unread++;
  }
  renderList();
  reportSeen(s);
}

/** Báo "đã xem" chỉ khi phiên đang mở trên màn hình và tab đang hiển thị; giá trị chỉ tăng. */
function reportSeen(s) {
  if (!s || s.closed || current !== s.id || !tabVisible()) return;
  let maxCustomer = 0;
  for (const msg of s.messages) if (msg.from === 'customer' && msg.id > maxCustomer) maxCustomer = msg.id;
  if (maxCustomer > s.seenByAgent && sock.send({ type: 'seen', sessionId: s.id, upTo: maxCustomer })) {
    s.seenByAgent = maxCustomer;
  }
}

document.addEventListener('visibilitychange', () => {
  const s = current && sessions.get(current);
  if (!s || !tabVisible()) return;
  s.unread = 0;
  renderList();
  reportSeen(s);
});

// ===== Vẽ giao diện =====

function renderList() {
  const ul = $('sessionList');
  ul.textContent = '';
  let activeCount = 0;
  for (const s of sessions.values()) {
    if (!s.closed) activeCount++;
    const li = el('li', (s.id === current ? 'active ' : '') + (s.closed ? 'ended' : ''));
    li.appendChild(el('span', 'dot' + (s.customerOnline && !s.closed ? ' on' : '')));
    const info = el('div', 'name');
    info.appendChild(el('div', '', s.customerName));
    info.appendChild(el('small', '', s.closed ? '(đã đóng)' : s.issue));
    li.appendChild(info);
    if (s.unread > 0) li.appendChild(el('span', 'badge', String(s.unread)));
    li.addEventListener('click', () => select(s.id));
    ul.appendChild(li);
  }
  $('mySessionsTitle').textContent = 'Phiên của tôi (' + activeCount + '/' + maxSessions + ')';
  $('noSessions').classList.toggle('hidden', sessions.size > 0);
  const totalUnread = [...sessions.values()].reduce((a, s) => a + s.unread, 0);
  document.title = (totalUnread ? '(' + totalUnread + ') ' : '') + 'Nhân viên hỗ trợ';
}

function renderQueue(items) {
  const ul = $('queueList');
  ul.textContent = '';
  items.forEach((q, i) => {
    const li = el('li');
    li.appendChild(el('div', '', (i + 1) + '. ' + q.name));
    li.appendChild(el('small', '', q.issue + ' · chờ từ ' + fmtTime(q.since)));
    ul.appendChild(li);
  });
  $('queueTitle').textContent = 'Hàng đợi (' + items.length + ')';
  $('noQueue').classList.toggle('hidden', items.length > 0);
}

function renderAgents() {
  const ul = $('agentList');
  ul.textContent = '';
  for (const a of agentsList) {
    const li = el('li');
    li.appendChild(el('span', 'dot' + (a.online ? ' on' : '')));
    li.appendChild(document.createTextNode(a.name + (me && a.username === me.username ? ' (bạn)' : '') + ' – ' + a.load + '/' + maxSessions));
    ul.appendChild(li);
  }
  // Danh sách nhân viên có thể nhận chuyển
  const sel = $('transferTo');
  const prev = sel.value;
  sel.textContent = '';
  sel.appendChild(el('option', '', 'Chuyển cho…')).value = '';
  for (const a of agentsList) {
    if (me && a.username === me.username) continue;
    const o = el('option', '', a.name + (a.online ? ' (' + a.load + '/' + maxSessions + ')' : ' (offline)'));
    o.value = a.username;
    o.disabled = !a.online || a.load >= maxSessions;
    sel.appendChild(o);
  }
  sel.value = prev;
}

function select(sid) {
  current = sid;
  const s = sessions.get(sid);
  if (s) s.unread = 0;
  renderList();
  renderChat();
  reportSeen(s);
  $('input').focus();
}

function renderChat() {
  const s = current && sessions.get(current);
  $('placeholder').classList.toggle('hidden', !!s);
  $('chatPane').classList.toggle('hidden', !s);
  if (!s) return;
  renderHeader();
  const box = $('messages');
  box.textContent = '';
  if (s.note) box.appendChild(el('div', 'msg system', s.note));
  for (const msg of s.messages) box.appendChild(renderMessage(msg, msg.from === 'agent', s.seenByCustomer));
  for (const o of outbox) {
    if (o.sid !== s.id) continue;
    const node = renderMessage({ from: 'agent', text: o.text, pending: true }, true);
    node.id = 'p-' + o.cid;
    box.appendChild(node);
  }
  box.scrollTop = box.scrollHeight;
  showTyping();
}

function renderHeader() {
  const s = sessions.get(current);
  if (!s) return;
  $('chatTitle').textContent = s.customerName + (s.closed ? '' : (s.customerOnline ? '  ● online' : '  ○ offline'));
  $('chatSub').textContent = s.closed ? s.closed : 'Vấn đề: ' + s.issue;
  const open = !s.closed;
  $('composer').classList.toggle('hidden', !open);
  $('transferBox').classList.toggle('hidden', !open);
  $('endBtn').classList.toggle('hidden', !open);
  $('closeBtn').classList.toggle('hidden', open);
}

function appendNode(node) {
  const box = $('messages');
  box.appendChild(node);
  box.scrollTop = box.scrollHeight;
}

function showTyping() {
  const s = sessions.get(current);
  clearTimeout(typingTimer);
  const on = s && s.typing && !s.closed;
  $('typing').textContent = on ? s.customerName + ' đang gõ…' : '';
  if (on) typingTimer = setTimeout(() => { s.typing = false; showTyping(); }, 5000);
}

function setConn(ok) {
  $('conn').textContent = ok ? 'Đã kết nối' : 'Mất kết nối – đang thử lại…';
  $('conn').classList.toggle('off', !ok);
  $('meDot').classList.toggle('on', ok);
}

function banner(text) {
  const b = $('banner');
  b.textContent = text;
  b.classList.remove('hidden');
  setTimeout(() => b.classList.add('hidden'), 4000);
}

function show(view) {
  $('loginView').classList.toggle('hidden', view !== 'login');
  $('deskView').classList.toggle('hidden', view !== 'desk');
}

function saveOutbox() { sessionStorage.setItem('ag_outbox', JSON.stringify(outbox)); }

// ===== Sự kiện =====

$('loginForm').addEventListener('submit', (e) => {
  e.preventDefault();
  $('loginErr').textContent = '';
  if (!sock.send({ type: 'agent_login', username: $('user').value.trim(), password: $('pass').value })) {
    $('loginErr').textContent = 'Chưa kết nối được server, thử lại sau giây lát.';
    return;
  }
  $('loginBtn').disabled = true;
  $('pass').value = '';
});

const typingNotifier = makeTypingNotifier((on) => {
  if (current) sock.send({ type: 'typing', sessionId: current, typing: on });
});

function sendCurrent() {
  const s = sessions.get(current);
  const text = $('input').value;
  if (!s || s.closed || !text.trim()) return;
  const o = { sid: s.id, cid: newCid(), text };
  outbox.push(o);
  saveOutbox();
  const node = renderMessage({ from: 'agent', text, pending: true }, true);
  node.id = 'p-' + o.cid;
  appendNode(node);
  sock.send({ type: 'msg', sessionId: s.id, text, cid: o.cid });
  $('input').value = '';
  typingNotifier.stop();
}

$('composer').addEventListener('submit', (e) => { e.preventDefault(); sendCurrent(); });
$('input').addEventListener('keydown', (e) => {
  if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendCurrent(); }
});
$('input').addEventListener('input', () => typingNotifier.poke());

$('endBtn').addEventListener('click', () => {
  const s = sessions.get(current);
  if (s && confirm('Kết thúc phiên với ' + s.customerName + '?')) sock.send({ type: 'end_session', sessionId: s.id });
});
$('closeBtn').addEventListener('click', () => {
  sessions.delete(current);
  current = sessions.size ? sessions.keys().next().value : null;
  renderList();
  renderChat();
});
$('transferBtn').addEventListener('click', () => {
  const to = $('transferTo').value;
  if (!to) { banner('Chọn nhân viên nhận trước'); return; }
  sock.send({ type: 'transfer', sessionId: current, to });
});
$('logoutBtn').addEventListener('click', () => {
  if (confirm('Đăng xuất? Các khách đang chat sẽ được chuyển lại hàng đợi.')) sock.send({ type: 'logout' });
});

// Mở trang giám sát ở cửa sổ mới (window.open sao chép sessionStorage nên dùng lại được token đăng nhập)
$('monitorBtn').addEventListener('click', () => window.open('monitor.html', '_blank'));

if (token) show('desk');
