'use strict';
// Trang giám sát mạng: nhận snapshot {type:"monitor"} mỗi giây từ server và vẽ lại.
// Đăng nhập bằng token của trang nhân viên (nếu mở từ đó) hoặc bằng tài khoản nhân viên.
// Mọi dữ liệu hiển thị bằng textContent.

const $ = (id) => document.getElementById(id);
const OPCODES = { 0: 'CONT', 1: 'TEXT', 2: 'BINARY', 8: 'CLOSE', 9: 'PING', 10: 'PONG' };
let token = sessionStorage.getItem('mon_token') || sessionStorage.getItem('ag_token');
let subscribed = false;

const sock = new ChatSocket({
  open() {
    setConn(true);
    subscribed = false;
    if (token) sock.send({ type: 'monitor_subscribe', token });
    else show('login');
  },
  close() { setConn(false); },
  message(m) {
    if (m.type === 'monitor_ok') {
      subscribed = true;
      token = m.token;
      sessionStorage.setItem('mon_token', token);
      $('who').textContent = 'Người xem: ' + m.name;
      show('mon');
    } else if (m.type === 'monitor_error') {
      token = null;
      sessionStorage.removeItem('mon_token');
      $('loginErr').textContent = m.message;
      $('loginBtn').disabled = false;
      show('login');
    } else if (m.type === 'monitor') {
      render(m);
    } else if (m.type === 'error') {
      $('loginErr').textContent = m.message;
      $('loginBtn').disabled = false;
    }
  }
});

$('loginForm').addEventListener('submit', (e) => {
  e.preventDefault();
  $('loginErr').textContent = '';
  if (!sock.send({ type: 'monitor_subscribe', username: $('user').value.trim(), password: $('pass').value })) {
    $('loginErr').textContent = 'Chưa kết nối được server.';
    return;
  }
  $('loginBtn').disabled = true;
  $('pass').value = '';
});

function show(v) {
  $('loginView').classList.toggle('hidden', v !== 'login');
  $('monView').classList.toggle('hidden', v !== 'mon');
}

function setConn(ok) {
  $('conn').textContent = ok ? 'Đã kết nối' : 'Mất kết nối – đang thử lại…';
  $('conn').classList.toggle('off', !ok);
}

function fmtBytes(n) {
  if (n < 1024) return n + ' B';
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB';
  return (n / 1024 / 1024).toFixed(2) + ' MB';
}

function fmtDur(sec) {
  const h = Math.floor(sec / 3600), m = Math.floor(sec % 3600 / 60), s = Math.floor(sec % 60);
  return (h ? h + 'h ' : '') + (h || m ? m + 'm ' : '') + s + 's';
}

function fmtClock(ts) {
  const d = new Date(ts);
  return d.toLocaleTimeString('vi-VN', { hour12: false }) + '.' + String(d.getMilliseconds()).padStart(3, '0');
}

function render(m) {
  const sv = m.server;
  $('updated').textContent = 'Cập nhật ' + new Date(m.ts).toLocaleTimeString('vi-VN', { hour12: false });

  // Thẻ tổng quan
  const cards = $('cards');
  cards.textContent = '';
  [
    ['Kết nối WebSocket', sv.connections],
    ['Số luồng JVM', sv.threads],
    ['Frame vào / giây', sv.framesInPerSec],
    ['Frame ra / giây', sv.framesOutPerSec],
    ['Tổng byte vào', fmtBytes(sv.bytesIn)],
    ['Tổng byte ra', fmtBytes(sv.bytesOut)],
    ['Thời gian chạy', fmtDur(sv.uptimeSec)]
  ].forEach(([label, value]) => {
    const c = el('div', 'mon-card');
    c.appendChild(el('div', 'v', String(value)));
    c.appendChild(el('div', 'l', label));
    cards.appendChild(c);
  });

  drawChart(m.history);

  // Bảng kết nối
  $('connCount').textContent = m.conns.length;
  const rows = $('connRows');
  rows.textContent = '';
  m.conns.sort((a, b) => a.id - b.id).forEach((c) => {
    const tr = el('tr');
    const rtt = c.rttMs == null ? '—' : c.rttMs.toFixed(c.rttMs < 10 ? 2 : 1) + ' ms';
    [c.id, c.remote.replace(/^\//, ''), c.role, fmtClock(c.since).slice(0, 8), fmtDur((m.ts - c.since) / 1000), rtt,
      c.framesIn, c.framesOut, fmtBytes(c.bytesIn), fmtBytes(c.bytesOut), c.queue]
      .forEach((v) => tr.appendChild(el('td', '', String(v))));
    if (c.queue > 50) tr.classList.add('warn');
    rows.appendChild(tr);
  });

  // Bảng frame
  const fr = $('frameRows');
  fr.textContent = '';
  m.frames.forEach((f) => {
    const tr = el('tr', f.dir === 'in' ? 'in' : 'out');
    [fmtClock(f.ts), '#' + f.conn, f.dir === 'in' ? '⬇ vào' : '⬆ ra', (OPCODES[f.op] || '?') + ' (' + f.op + ')',
      f.fin ? '1' : '0', f.mask ? '1' : '0', f.len]
      .forEach((v) => tr.appendChild(el('td', '', String(v))));
    fr.appendChild(tr);
  });
}

/** Biểu đồ đường tự vẽ bằng canvas 2D: frame vào/ra mỗi giây. */
function drawChart(hist) {
  const cv = $('chart');
  const dpr = window.devicePixelRatio || 1;
  const w = cv.clientWidth, h = cv.clientHeight;
  if (cv.width !== w * dpr) { cv.width = w * dpr; cv.height = h * dpr; }
  const g = cv.getContext('2d');
  g.setTransform(dpr, 0, 0, dpr, 0, 0);
  g.clearRect(0, 0, w, h);
  const padL = 44, padR = 10, padT = 10, padB = 22;
  const pw = w - padL - padR, ph = h - padT - padB;
  let max = 5;
  hist.forEach((p) => { max = Math.max(max, p.in, p.out); });
  max = niceMax(max);

  // Lưới + nhãn trục Y
  g.font = '11px system-ui, sans-serif';
  g.fillStyle = '#6b7280';
  g.strokeStyle = '#e5e7eb';
  g.lineWidth = 1;
  for (let i = 0; i <= 4; i++) {
    const y = padT + ph - ph * i / 4;
    g.beginPath(); g.moveTo(padL, y); g.lineTo(padL + pw, y); g.stroke();
    g.textAlign = 'right';
    g.fillText(String(Math.round(max * i / 4)), padL - 6, y + 4);
  }
  // Nhãn trục X: giây trước hiện tại
  for (let s = 0; s <= 60; s += 15) {
    const x = padL + pw - pw * s / 59;
    g.textAlign = s === 0 ? 'right' : (s === 60 ? 'left' : 'center'); // không để nhãn ở mép bị cắt
    g.fillText(s === 0 ? 'bây giờ' : '-' + s + 's', Math.max(padL, x), h - 6);
  }
  const line = (key, color) => {
    if (hist.length < 2) return;
    g.strokeStyle = color;
    g.lineWidth = 2;
    g.beginPath();
    hist.forEach((p, i) => {
      const x = padL + pw - pw * (hist.length - 1 - i) / 59;
      const y = padT + ph - ph * p[key] / max;
      if (i === 0) g.moveTo(x, y); else g.lineTo(x, y);
    });
    g.stroke();
  };
  line('in', '#2563eb');
  line('out', '#16a34a');
}

function niceMax(v) {
  const p = Math.pow(10, Math.floor(Math.log10(v)));
  for (const k of [1, 2, 5, 10]) if (k * p >= v) return k * p;
  return 10 * p;
}

if (!token) show('login');
