// Đổi báo cáo thành file CSV để mở bằng Excel. Hàm thuần: nhận báo cáo, trả về chữ.
// Số thời gian ghi bằng giây (số thật) để Excel tính tiếp được, không ghi kiểu "2 phút 5 giây".

const HEADER = [
  'Nhóm', 'Tên', 'Cuộc chat', 'Được tiếp', 'Bỏ hàng', 'Để lời nhắn',
  'Chờ TB (giây)', 'Trả lời câu đầu (giây)', 'Xử lý TB (giây)', 'Xử lý lâu nhất (giây)',
  'Bị nhắc', 'Điểm sao TB', 'Lượt chấm',
];

/** null (chưa có số liệu) thì để ô trống, khác với 0. */
const seconds = (ms) => (ms === null || ms === undefined ? '' : Math.round(ms / 1000));
const value = (number) => (number === null || number === undefined ? '' : number);

/** Ô có dấu phẩy, ngoặc kép hay xuống dòng thì bọc trong ngoặc kép, ngoặc kép bên trong nhân đôi (chuẩn CSV). */
export function csvCell(text) {
  const cell = String(text);
  if (!/[",\n]/.test(cell)) return cell;
  return `"${cell.replace(/"/g, '""')}"`;
}

function row(group, stats) {
  return [
    group, stats.name, stats.total, stats.served, stats.missed, stats.noted,
    seconds(stats.avgWaitMs), seconds(stats.avgReplyMs), seconds(stats.avgHandleMs), seconds(stats.maxHandleMs),
    value(stats.reminders), value(stats.ratingAvg), stats.ratingCount,
  ];
}

/** report = dữ liệu tin "report" của server. Trả về nội dung file CSV (chưa có BOM). */
export function reportToCsv(report) {
  const rows = [HEADER];
  rows.push(row(`Cả kỳ ${report.from} đến ${report.to}`, { ...report.total, name: 'Tổng' }));
  report.departments.forEach((stats) => rows.push(row('Phòng ban', stats)));
  report.agents.forEach((stats) => rows.push(row('Nhân viên', stats)));
  report.days.forEach((stats) => rows.push(row('Ngày', stats)));
  return rows.map((cells) => cells.map(csvCell).join(',')).join('\n');
}
