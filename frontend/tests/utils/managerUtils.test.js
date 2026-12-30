import assert from 'node:assert/strict';
import test from 'node:test';

import { formatDay, getLastDays } from '~/utils/dateRange';
import { insertText } from '~/utils/insertText';

test('7 ngày gần nhất tính cả hôm nay, qua được đầu tháng và đầu năm', () => {
  assert.deepEqual(getLastDays(7, new Date(2027, 0, 3)), { from: '2026-12-28', to: '2027-01-03' });
  assert.deepEqual(getLastDays(1, new Date(2026, 1, 9)), { from: '2026-02-09', to: '2026-02-09' });
  assert.equal(formatDay('2026-02-09'), '9/2');
});

test('chèn câu mẫu không làm mất chữ đang gõ dở', () => {
  assert.equal(insertText('  ', 'Chào bạn'), 'Chào bạn');
  assert.equal(insertText('Dạ, ', 'chào bạn'), 'Dạ, chào bạn');
});
