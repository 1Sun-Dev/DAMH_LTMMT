const pad = (n) => String(n).padStart(2, '0');

/** Ngày theo giờ máy người dùng, đúng dạng ô chọn ngày cần: "2026-12-30". */
export function toDateValue(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** Khoảng ngày kết thúc ở hôm nay, tính cả hôm nay: getLastDays(7) là 7 ngày gần nhất. */
export function getLastDays(count, today = new Date()) {
  const from = new Date(today);
  from.setDate(from.getDate() - (count - 1));
  return { from: toDateValue(from), to: toDateValue(today) };
}

/** "2026-12-30" -> "30/12" */
export function formatDay(value) {
  const [, month, day] = value.split('-');
  return `${Number(day)}/${Number(month)}`;
}
