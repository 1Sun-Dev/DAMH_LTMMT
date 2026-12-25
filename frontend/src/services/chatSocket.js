/**
 * WebSocket tự kết nối lại.
 * - Mất kết nối: thử lại sau 0.5s, 1s, 2s, 4s, tối đa 5s.
 * - Heartbeat: 15s không nghe gì thì gửi ping, 25s thì coi như kết nối đã chết
 *   (trình duyệt không tự phát hiện được khi mạng bị rút đột ngột).
 */
export class ChatSocket {
  constructor(handlers) {
    this.h = handlers;
    this.retry = 0;
    this.ws = null;
    this.lastRecv = 0;
    this.timers = {};
  }

  start() {
    this.connect();
    this.timers.heartbeat = setInterval(() => this.heartbeat(), 5000);
  }

  /** Rời trang chat: đóng hẳn, không tự nối lại nữa. */
  stop() {
    clearInterval(this.timers.heartbeat);
    clearTimeout(this.timers.retry);
    const { ws } = this;
    this.ws = null; // onclose, onmessage của kết nối cũ sẽ bị bỏ qua
    ws?.close();
  }

  connect() {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws';
    const ws = new WebSocket(`${proto}://${location.host}/ws`);
    this.ws = ws;
    ws.onopen = () => {
      if (this.ws !== ws) return;
      this.retry = 0;
      this.lastRecv = Date.now();
      this.h.open();
    };
    ws.onmessage = (e) => {
      if (this.ws !== ws) return;
      this.lastRecv = Date.now();
      let m;
      try { m = JSON.parse(e.data); } catch { return; }
      if (m.type !== 'pong') this.h.message(m);
    };
    ws.onclose = () => {
      if (this.ws !== ws) return;
      this.h.close();
      this.timers.retry = setTimeout(() => this.connect(), Math.min(5000, 500 * 2 ** this.retry++));
    };
  }

  heartbeat() {
    if (!this.isOpen()) return;
    const silent = Date.now() - this.lastRecv;
    if (silent > 25000) this.ws.close();
    else if (silent > 15000) this.send({ type: 'ping' });
  }

  /** Trả về false nếu đang mất mạng; tin chat khi đó vẫn nằm trong outbox. */
  send(obj) {
    if (!this.isOpen()) return false;
    this.ws.send(JSON.stringify(obj));
    return true;
  }

  isOpen() { return this.ws?.readyState === WebSocket.OPEN; }
}
