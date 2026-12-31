import assert from 'node:assert/strict';
import test from 'node:test';

import { csvCell, reportToCsv } from '~/pages/agent/helpers';

const stats = (name, extra) => ({
  name, total: 2, served: 2, missed: 0, noted: 0, avgWaitMs: 61000, avgReplyMs: 4400,
  avgHandleMs: 300000, maxHandleMs: 420000, reminders: 1, ratingAvg: 4.5, ratingCount: 2, ...extra,
});

test('ô CSV có dấu phẩy, ngoặc kép, xuống dòng thì được bọc đúng chuẩn', () => {
  assert.equal(csvCell('An'), 'An');
  assert.equal(csvCell('Phòng Tư vấn, tầng 2'), '"Phòng Tư vấn, tầng 2"');
  assert.equal(csvCell('nói "ok"'), '"nói ""ok"""');
  assert.equal(csvCell(0), '0');
});

test('báo cáo thành CSV: đủ nhóm, thời gian ghi bằng giây, chưa có số liệu thì để trống', () => {
  const report = {
    from: '2026-12-01', to: '2026-12-31',
    total: stats('Tổng'),
    departments: [stats('Tư vấn')],
    agents: [stats('Nguyễn Văn An'), stats('Đỗ Mai Lan (quản lý)', { avgHandleMs: null, maxHandleMs: null })],
    days: [stats('2026-12-31')],
  };
  const lines = reportToCsv(report).split('\n');
  assert.equal(lines.length, 6); // tiêu đề + tổng + 1 phòng + 2 người + 1 ngày
  assert.ok(lines[0].startsWith('Nhóm,Tên,Cuộc chat'));
  assert.equal(lines[1], 'Cả kỳ 2026-12-01 đến 2026-12-31,Tổng,2,2,0,0,61,4,300,420,1,4.5,2');
  assert.ok(lines[4].includes(',4,,,1,'), 'quản lý chưa có thời gian xử lý thì ô trống: ' + lines[4]);
});
