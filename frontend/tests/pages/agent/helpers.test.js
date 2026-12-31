import assert from 'node:assert/strict';
import test from 'node:test';

import { formatRating, getAgentStatus, getSessionPreview, groupByDepartment } from '~/pages/agent/helpers';

test('đồng nghiệp offline hoặc đủ khách thì không nhận chuyển', () => {
  assert.deepEqual(getAgentStatus({ online: false, load: 0, max: 3 }), { available: false, label: 'Offline' });
  assert.equal(getAgentStatus({ online: true, load: 3, max: 3 }).available, false);
  assert.deepEqual(getAgentStatus({ online: true, paused: true, load: 1, max: 3 }), { available: false, label: 'Đang tạm nghỉ, giữ 1/3 khách' });
  assert.deepEqual(getAgentStatus({ online: true, load: 1, max: 3 }), { available: true, label: 'Đang giữ 1/3 khách' });
  assert.deepEqual(getAgentStatus({ online: true, load: 5, max: 3 }), { available: false, label: 'Đang giữ 5 khách' }, 'tự chọn thêm thì vượt mức');
});

test('gộp theo phòng: không tính người bị khóa, chỉ đếm người online và không tạm nghỉ', () => {
  const agents = [{ department: 'a', online: true }, { department: 'a', online: false }, { department: 'a', online: true, paused: true }, { department: 'a', online: false, disabled: true }];
  const [a, b] = groupByDepartment([{ id: 'a', name: 'A' }, { id: 'b', name: 'B' }], [{ department: 'b' }], agents);
  assert.deepEqual([a.staffCount, a.onDutyCount, a.waiting.length], [3, 1, 0]);
  assert.deepEqual([b.staffCount, b.waiting.length], [0, 1]);
});

test('khách của phòng: gồm đang chờ và đang chat, biết ai đang nhắn nhiều phòng', () => {
  const departments = [{ id: 'a', name: 'A' }, { id: 'b', name: 'B' }, { id: 'c', name: 'C' }];
  const queue = [{ sessionId: '1', customer: 'lan', name: 'Lan', department: 'b' }];
  const activeChats = [
    { sessionId: '2', customer: 'lan', name: 'Lan', department: 'a', agent: 'nv1' },
    { sessionId: '3', customer: 'lan2', name: 'Lan', department: 'a', agent: 'nv1' }, // trùng họ tên nhưng là người khác
    { sessionId: '4', customer: null, name: 'Cũ', department: 'a', agent: 'nv1' },
    { sessionId: '5', customer: null, name: 'Cũ', department: 'b', agent: 'nv2' },
  ];
  const [a, b, c] = groupByDepartment(departments, queue, [], activeChats);
  assert.deepEqual([a.waiting.length, a.active.length], [0, 3]);
  assert.deepEqual([b.waiting.length, b.active.length], [1, 1]);
  assert.deepEqual([c.waiting.length, c.active.length], [0, 0]);
  assert.deepEqual(a.active.map((chat) => chat.rooms), [['b', 'a'], ['a'], ['a']]);
  assert.deepEqual(b.waiting[0].rooms, ['b', 'a']);
});

test('điểm sao viết kiểu Việt, chưa ai chấm thì nói rõ', () => {
  assert.equal(formatRating(4.5, 12), '4,5 sao, 12 lượt');
  assert.equal(formatRating(null, 0), 'Chưa có đánh giá');
  assert.equal(getAgentStatus({ disabled: true, online: false, load: 0, max: 3 }).label, 'Đã khóa');
});

test('dòng xem trước: đóng > đang gõ > tin cuối > vấn đề', () => {
  const session = { issue: 'Hỏng máy', messages: [{ from: 'agent', text: 'Chào' }, { from: 'system', text: 'x' }] };
  assert.equal(getSessionPreview(session), 'Bạn: Chào');
  assert.equal(getSessionPreview({ ...session, typing: true }), 'Đang gõ…');
  assert.equal(getSessionPreview({ ...session, typing: true, closed: 'x' }), 'Đã đóng');
  assert.equal(getSessionPreview({ ...session, messages: [] }), 'Hỏng máy');
});

test('dòng xem trước của tin chỉ có ảnh/video thì ghi Ảnh/Video thay cho chữ trống', () => {
  const photo = { issue: 'x', messages: [{ from: 'customer', text: '', attachment: { kind: 'image' } }] };
  assert.equal(getSessionPreview(photo), '📷 Ảnh');
  const video = { issue: 'x', messages: [{ from: 'agent', text: '', attachment: { kind: 'video' } }] };
  assert.equal(getSessionPreview(video), 'Bạn: 🎬 Video');
});

test('khung quản lý đang xem: dòng phụ theo tình trạng cuộc chat', async () => {
  const { getWatchSubtitle } = await import('~/pages/agent/helpers');
  assert.equal(getWatchSubtitle(null, false), 'Không còn nhân viên phụ trách');
  assert.equal(getWatchSubtitle({ agentName: 'An' }, false), 'Đang chat với An');
  assert.equal(getWatchSubtitle({ agentName: 'Đỗ Mai Lan' }, true), 'Bạn đang phụ trách cuộc chat này');
});

test('tin cuối là tin nội bộ của quản lý thì dòng xem trước ghi rõ', () => {
  const session = { issue: 'x', messages: [{ from: 'manager', internal: true, text: 'Giảm 10% cho khách' }] };
  assert.equal(getSessionPreview(session), 'Quản lý nhắn riêng: Giảm 10% cho khách');
});

test('đếm cuộc chat để khách chờ trả lời quá lâu; dòng xem trước báo khách đang chờ', async () => {
  const { countOverdue } = await import('~/pages/agent/helpers');
  assert.equal(countOverdue([{ overdue: true }, { overdue: false }, {}]), 1);
  assert.equal(getSessionPreview({ issue: 'x', overdue: true, messages: [{ from: 'customer', text: 'alo' }] }), '⏰ Khách đang chờ bạn trả lời');
});

test('tin cuối là câu trả lời tự động thì dòng xem trước ghi Bot', () => {
  assert.equal(getSessionPreview({ issue: 'x', messages: [{ from: 'bot', text: 'Đơn từ 300.000đ miễn phí ship' }] }), 'Bot: Đơn từ 300.000đ miễn phí ship');
});
