import assert from 'node:assert/strict';
import test from 'node:test';

import { cn } from '~/utils/cn';
import { formatTime } from '~/utils/formatTime';
import { formatWait } from '~/utils/formatWait';
import { getInitial } from '~/utils/getInitial';
import { getChatPath, readDepartmentId } from '~/utils/routes';

test('formatTime thêm số 0 ở đầu', () => {
  assert.equal(formatTime(new Date(2026, 0, 1, 9, 5).getTime()), '09:05');
});

test('formatWait đổi theo phút và giờ', () => {
  const minutes = (n) => n * 60000;
  assert.equal(formatWait(0, minutes(0.5)), 'vừa vào');
  assert.equal(formatWait(0, minutes(5)), 'chờ 5 phút');
  assert.equal(formatWait(0, minutes(65)), 'chờ 1 giờ 5 phút');
  assert.equal(formatWait(minutes(5), 0), 'vừa vào', 'đồng hồ lệch không ra số âm');
});

test('getInitial lấy chữ đầu của tên gọi', () => {
  assert.equal(getInitial('Nguyễn Văn an'), 'A');
  assert.equal(getInitial('   '), '?');
  assert.equal(getInitial(), '?');
});

test('link vào chat mang theo phòng và đọc lại được', () => {
  assert.equal(getChatPath('ky-thuat'), '/chat?phong=ky-thuat');
  assert.equal(readDepartmentId('?phong=ky-thuat'), 'ky-thuat');
  assert.equal(readDepartmentId(''), '');
});

test('cn giữ cỡ chữ riêng khi đi cùng màu chữ', () => {
  assert.equal(cn('text-ui', 'text-heading'), 'text-ui text-heading');
  assert.equal(cn('px-5', 'px-4'), 'px-4');
});
