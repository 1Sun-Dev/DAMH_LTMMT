import { formatTime } from '~/utils/formatTime';

const KB = 1024;
const MB = KB * 1024;
const comma = (number, digits) => number.toFixed(digits).replace('.', ',');

/** "512 B", "1,5 KB", "2,25 MB" */
export function formatBytes(bytes) {
  if (bytes < KB) return `${bytes} B`;
  if (bytes < MB) return `${comma(bytes / KB, 1)} KB`;
  return `${comma(bytes / MB, 2)} MB`;
}

/** "42 giây", "5 phút 3 giây", "2 giờ 10 phút" */
export function formatDuration(ms) {
  const seconds = Math.max(0, Math.floor(ms / 1000));
  const minutes = Math.floor(seconds / 60);
  if (minutes < 1) return `${seconds} giây`;
  if (minutes < 60) return `${minutes} phút ${seconds % 60} giây`;
  return `${Math.floor(minutes / 60)} giờ ${minutes % 60} phút`;
}

/** "0,42 ms"; chưa đo được thì "đang đo" */
export function formatRtt(ms) {
  return ms === null ? 'đang đo' : `${comma(ms, 2)} ms`;
}

/** 14:05:09 */
export function formatClock(ts) {
  return `${formatTime(ts)}:${String(new Date(ts).getSeconds()).padStart(2, '0')}`;
}

const ROLES = { customer: 'Khách', agent: 'Nhân viên', manager: 'Quản lý' };

/** "Khách khach1"; kết nối chưa đăng nhập thì "Chưa đăng nhập" */
export function formatWho({ role, username }) {
  return role ? `${ROLES[role]} ${username}` : 'Chưa đăng nhập';
}
