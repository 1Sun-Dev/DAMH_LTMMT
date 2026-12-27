import assert from 'node:assert/strict';
import test from 'node:test';

import { getChatHeading, getDepartmentHint, getNoteError, getPastSessions, getPhases, getWaitingText } from '~/pages/customer/helpers';

test('tiêu đề khung chat theo tình trạng phiên', () => {
  const active = { status: 'active', agentName: 'An', agentOnline: true };
  assert.deepEqual(getChatHeading(active, true), { title: 'An', subtitle: 'Đang online' });
  assert.equal(getChatHeading(active, false).subtitle, 'Đang nối lại', 'mất mạng thì không báo online');
  assert.equal(getChatHeading({ status: 'waiting' }, true).title, 'Đang chờ nhân viên');
  assert.equal(getChatHeading({ status: 'ended', canRate: true, rating: 0 }, true).title, 'Phiên chat đã kết thúc');
});

test('gợi ý của phòng theo người trực và hàng đợi', () => {
  assert.equal(getDepartmentHint({ online: false, waiting: 2 }), 'Chưa có ai trực');
  assert.equal(getDepartmentHint({ online: true, waiting: 2 }), '2 người chờ');
  assert.equal(getDepartmentHint({ online: true, waiting: 0 }), 'Vào được ngay');
  const department = { online: true, waiting: 2 };
  assert.equal(getDepartmentHint(department, { status: 'active', agentName: 'An' }), 'Đang chat với An');
  assert.equal(getDepartmentHint(department, { status: 'waiting', position: 2 }), 'Đang chờ nhân viên');
  assert.equal(getDepartmentHint(department, { status: 'ended' }), '2 người chờ');
});

test('lời trấn an lúc chờ: không nói thứ hạng, chưa có ai trực thì không hứa', () => {
  const session = { position: 3, departmentName: 'Tư vấn', deptOnline: true };
  const waiting = getWaitingText(session);
  assert.equal(waiting.title, 'Bạn chờ chúng tôi một chút nhé');
  assert.doesNotMatch(waiting.title + waiting.body, /\d/);
  assert.equal(getWaitingText({ ...session, position: 1 }).title, 'Sắp tới lượt bạn rồi');
  const empty = getWaitingText({ ...session, position: 1, deptOnline: false });
  assert.match(empty.body, /chưa có nhân viên trực/);
  assert.doesNotMatch(empty.title + empty.body, /ngay|Sắp/);
});

test('kết thúc khi chưa gặp nhân viên thì không nói là đã hỗ trợ', () => {
  const ended = { status: 'ended', canRate: false, rating: 0 };
  const statuses = (session) => getPhases(session).map((phase) => phase.status);
  assert.deepEqual(statuses(ended), ['waiting', 'ended']);
  assert.deepEqual(statuses({ ...ended, rating: 4 }), ['waiting', 'active', 'ended'], 'đã chấm sao tức là đã gặp');
  assert.deepEqual(statuses({ status: 'waiting' }), ['waiting', 'active', 'ended']);
  assert.equal(getChatHeading({ ...ended, endReason: 'ended' }, true).title, 'Bạn đã rời hàng đợi');
  assert.equal(getChatHeading({ ...ended, endReason: 'abandoned' }, true).subtitle, 'Do mất kết nối quá lâu');
  assert.equal(getChatHeading({ ...ended, canRate: true, endReason: 'idle' }, true).title, 'Phiên chat đã tự đóng');
  assert.equal(getChatHeading({ ...ended, endReason: 'note' }, true).title, 'Đã nhận lời nhắn của bạn');
});

test('lời nhắn phải có cách liên hệ và nội dung', () => {
  assert.match(getNoteError({ contact: ' ', text: 'Gọi lại' }), /điện thoại/);
  assert.match(getNoteError({ contact: '0900', text: '' }), /lời nhắn/);
  assert.equal(getNoteError({ contact: '0900', text: 'Gọi lại' }), '');
});

test('tin cũ chỉ hiện ở đúng phòng, không lặp cuộc đang mở', () => {
  const history = { department: 'tu-van', sessions: [{ id: 'a' }, { id: 'b' }] };
  assert.deepEqual(getPastSessions(history, 'tu-van').map((item) => item.id), ['a', 'b']);
  assert.deepEqual(getPastSessions(history, 'tu-van', 'b').map((item) => item.id), ['a']);
  assert.deepEqual(getPastSessions(history, 'ky-thuat'), []);
});
