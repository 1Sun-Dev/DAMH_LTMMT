const pad = (n) => String(n).padStart(2, '0');

/** 14:05 */
export function formatTime(ts) {
  const date = new Date(ts);
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
