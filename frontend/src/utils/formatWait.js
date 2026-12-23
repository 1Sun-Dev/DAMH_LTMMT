/** "vừa vào", "chờ 5 phút", "chờ 1 giờ 5 phút" */
export function formatWait(since, now = Date.now()) {
  const minutes = Math.max(0, Math.floor((now - since) / 60000));
  if (minutes < 1) return 'vừa vào';
  if (minutes < 60) return `chờ ${minutes} phút`;
  return `chờ ${Math.floor(minutes / 60)} giờ ${minutes % 60} phút`;
}
