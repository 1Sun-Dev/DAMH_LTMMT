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
 * Gửi lại các tin chưa được server xác nhận, từng đợt 10 tin mỗi 2.5s để không vượt giới hạn tốc độ.
 * list() trả về các tin còn gửi được; gửi trùng cũng không sao vì server lọc theo cid.
 */
function makeOutboxSender(list, sendOne) {
  let timer = null;
  function later() { clearTimeout(timer); timer = setTimeout(flush, 2500); }
  function flush() {
    clearTimeout(timer);
    const items = list();
    if (!items.length) return;
    items.slice(0, 10).forEach(sendOne);
    later();
  }
  return { flush, later };
}

/** Vẽ một tin nhắn. mine = tin do chính người đang xem gửi. */
function renderMessage(m, mine) {
  if (m.from === 'system') return el('div', 'msg system', m.text);
  const wrap = el('div', 'msg ' + (mine ? 'mine' : 'theirs'));
  if (!mine) wrap.appendChild(el('div', 'who', m.name));
  wrap.appendChild(el('div', 'text', m.text));
  wrap.appendChild(el('div', 'time', m.pending ? 'đang gửi…' : fmtTime(m.ts)));
  if (m.pending) wrap.classList.add('pending');
  return wrap;
}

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
