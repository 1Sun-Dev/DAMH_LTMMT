import assert from 'node:assert/strict';
import test from 'node:test';

import { formatRating, getAgentStatus, getSessionPreview, groupByDepartment } from '~/pages/agent/helpers';

test('đồng nghiệp offline hoặc đủ khách thì không nhận chuyển', () => {
  assert.deepEqual(getAgentStatus({ online: false, load: 0 }, 3), { available: false, label: 'Offline' });
  assert.equal(getAgentStatus({ online: true, load: 3 }, 3).available, false);
  assert.deepEqual(getAgentStatus({ online: true, paused: true, load: 1 }, 3), { available: false, label: 'Đang tạm nghỉ, giữ 1/3 khách' });
  assert.deepEqual(getAgentStatus({ online: true, load: 1 }, 3), { available: true, label: 'Đang giữ 1/3 khách' });
});

test('gộp theo phòng: không tính người bị khóa, chỉ đếm người online và không tạm nghỉ', () => {
  const agents = [{ department: 'a', online: true }, { department: 'a', online: false }, { department: 'a', online: true, paused: true }, { department: 'a', online: false, disabled: true }];
  const [a, b] = groupByDepartment([{ id: 'a', name: 'A' }, { id: 'b', name: 'B' }], [{ department: 'b' }], agents);
  assert.deepEqual([a.staffCount, a.onDutyCount, a.waiting.length], [3, 1, 0]);
  assert.deepEqual([b.staffCount, b.waiting.length], [0, 1]);
});

test('điểm sao viết kiểu Việt, chưa ai chấm thì nói rõ', () => {
  assert.equal(formatRating(4.5, 12), '4,5 sao, 12 lượt');
  assert.equal(formatRating(null, 0), 'Chưa có đánh giá');
  assert.equal(getAgentStatus({ disabled: true, online: false, load: 0 }, 3).label, 'Đã khóa');
});

test('dòng xem trước: đóng > đang gõ > tin cuối > vấn đề', () => {
  const session = { issue: 'Hỏng máy', messages: [{ from: 'agent', text: 'Chào' }, { from: 'system', text: 'x' }] };
  assert.equal(getSessionPreview(session), 'Bạn: Chào');
  assert.equal(getSessionPreview({ ...session, typing: true }), 'Đang gõ…');
  assert.equal(getSessionPreview({ ...session, typing: true, closed: 'x' }), 'Đã đóng');
  assert.equal(getSessionPreview({ ...session, messages: [] }), 'Hỏng máy');
});
