import assert from 'node:assert/strict';
import test from 'node:test';

import { countLongWaits, formatAverage, formatShare, formatStars, getRecordOutcome, groupByDepartment, isLongWait } from '~/pages/agent/helpers';

test('chờ đủ 5 phút mới báo đỏ', () => {
  const now = 10 * 60000;
  assert.equal(isLongWait(5 * 60000 + 1, now), false);
  assert.equal(isLongWait(5 * 60000, now), true);
  assert.equal(countLongWaits([{ since: 0 }, { since: now }], now), 1);
});

test('báo cáo: chưa có số liệu thì ghi gạch, không ghi 0', () => {
  assert.equal(formatAverage(null), '–');
  assert.equal(formatStars(null, 0), '–');
  assert.equal(formatStars(4.5, 12), '4,5 (12)');
  assert.equal(formatShare(1, 3), '1 (33%)');
  assert.equal(formatShare(0, 0), '0');
});

test('kết cục của cuộc chat đã kết thúc', () => {
  assert.equal(getRecordOutcome({ endReason: 'note' }), 'Để lại lời nhắn');
  assert.equal(getRecordOutcome({ agentName: null, endReason: 'ended' }), 'Khách rời hàng đợi');
  assert.equal(getRecordOutcome({ agentName: 'An', endReason: 'ended' }), 'An tiếp');
});

test('phòng đã ẩn chỉ hiện khi còn khách ở đó', () => {
  const rooms = [{ id: 'a', name: 'A', hidden: true }, { id: 'b', name: 'B', hidden: true }, { id: 'c', name: 'C' }];
  const shown = groupByDepartment(rooms, [{ sessionId: 's', customer: 'lan', department: 'b' }], []);
  assert.deepEqual(shown.map((room) => room.id), ['b', 'c']);
});
