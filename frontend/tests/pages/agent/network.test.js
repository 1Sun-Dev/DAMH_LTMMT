import assert from 'node:assert/strict';
import test from 'node:test';

import { buildLinePath, formatBytes, formatDuration, formatRtt, formatWho } from '~/pages/agent/helpers';

test('số byte, thời lượng và RTT viết cho người đọc', () => {
  assert.deepEqual([512, 1536, 2359296].map(formatBytes), ['512 B', '1,5 KB', '2,25 MB']);
  assert.deepEqual([42000, 303000, 7800000].map(formatDuration), ['42 giây', '5 phút 3 giây', '2 giờ 10 phút']);
  assert.deepEqual([0.424, null].map(formatRtt), ['0,42 ms', 'đang đo']);
});

test('kết nối chưa đăng nhập thì không có vai trò', () => {
  assert.equal(formatWho({ role: 'customer', username: 'khach1' }), 'Khách khach1');
  assert.equal(formatWho({ role: null, username: null }), 'Chưa đăng nhập');
});

test('đường biểu đồ: số lớn nhất ở mép trên, số 0 ở đáy', () => {
  assert.equal(buildLinePath([0, 10, 5], 10, 100, 40), 'M0.0 40.0L50.0 0.0L100.0 20.0');
  assert.equal(buildLinePath([3], 3, 100, 40), 'M0.0 0.0');
});
