'use strict';
// Tiện ích dùng chung cho trang khách hàng và nhân viên.

/**
 * WebSocket tự kết nối lại.
 * - Khi mất kết nối: thử lại sau 0.5s, 1s, 2s, 4s... tối đa 5s.
 * - Heartbeat phía ứng dụng: 15s gửi {type:"ping"}, nếu 10s không có phản hồi thì coi như chết
 *   (trình duyệt không tự phát hiện được khi mạng bị rút đột ngột).
 */
class ChatSocket {
  constructor(handlers) {
    this.h = handlers;
    this.retry = 0;
    this.ws = null;
    this.lastRecv = 0;
    this.connect();
    setInterval(() => this.heartbeat(), 5000);
  }

  connect() {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws';
    const ws = new WebSocket(proto + '://' + location.host + '/ws');
    this.ws = ws;
    ws.onopen = () => {
      this.retry = 0;
      this.lastRecv = Date.now();
      this.h.open();
    };
    ws.onmessage = (e) => {
      this.lastRecv = Date.now();
      let m;
      try { m = JSON.parse(e.data); } catch (err) { return; }
      if (m.type === 'pong') return;
      this.h.message(m);
    };
    ws.onclose = () => {
      if (this.ws !== ws) return;
      this.h.close();
      const delay = Math.min(5000, 500 * Math.pow(2, this.retry++));
      setTimeout(() => this.connect(), delay);
    };
  }

  heartbeat() {
    if (!this.ws || this.ws.readyState !== WebSocket.OPEN) return;
    if (Date.now() - this.lastRecv > 25000) { this.ws.close(); return; } // quá lâu không nghe gì
    if (Date.now() - this.lastRecv > 15000) this.send({ type: 'ping' });
  }

  send(obj) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(JSON.stringify(obj));
      return true;
    }
    return false;
  }

  isOpen() { return this.ws && this.ws.readyState === WebSocket.OPEN; }
}

/** Tạo phần tử; nội dung luôn gán bằng textContent -> chống XSS. */
function el(tag, cls, text) {
  const e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text !== undefined && text !== null) e.textContent = text;
  return e;
}

function fmtTime(ts) {
  const d = new Date(ts);
  return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
}

function newCid() {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 10);
}

/**
 * Vẽ một tin nhắn. mine = tin do chính người đang xem gửi.
 * seenUpTo = phía bên kia đã xem đến id nào -> tin của mình hiện "✓ Đã gửi" hoặc "✓✓ Đã xem".
 */
function renderMessage(m, mine, seenUpTo) {
  if (m.from === 'system') return el('div', 'msg system', m.text);
  const wrap = el('div', 'msg ' + (mine ? 'mine' : 'theirs'));
  if (m.id) wrap.dataset.id = m.id;
  if (!mine) wrap.appendChild(el('div', 'who', m.name));
  wrap.appendChild(el('div', 'text', m.text));
  const time = el('div', 'time', m.pending ? 'đang gửi…' : fmtTime(m.ts));
  if (mine && !m.pending) time.appendChild(el('span', 'receipt', ''));
  wrap.appendChild(time);
  if (m.pending) wrap.classList.add('pending');
  if (mine && !m.pending) setReceipt(wrap, seenUpTo || 0);
  return wrap;
}

function setReceipt(node, seenUpTo) {
  const r = node.querySelector('.receipt');
  if (!r) return;
  const seen = Number(node.dataset.id) <= seenUpTo;
  r.textContent = seen ? ' · ✓✓ Đã xem' : ' · ✓ Đã gửi';
  r.classList.toggle('seen', seen);
}

/** Cập nhật trạng thái đã gửi/đã xem cho mọi tin của mình trong khung chat. */
function updateReceipts(box, seenUpTo) {
  box.querySelectorAll('.msg.mine[data-id]').forEach((n) => setReceipt(n, seenUpTo));
}

/** Chỉ báo "đã xem" khi tab đang hiển thị (không bị ẩn/thu nhỏ). */
function tabVisible() { return document.visibilityState === 'visible'; }

/** Gửi trạng thái "đang gõ" có điều tiết: bật khi gõ, tự tắt sau 2s không gõ. */
function makeTypingNotifier(sendFn) {
  let on = false, timer = null;
  return {
    poke() {
      if (!on) { on = true; sendFn(true); }
      clearTimeout(timer);
      timer = setTimeout(() => { on = false; sendFn(false); }, 2000);
    },
    stop() {
      clearTimeout(timer);
      if (on) { on = false; sendFn(false); }
    }
  };
}
