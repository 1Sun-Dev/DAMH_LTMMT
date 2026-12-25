import assert from 'node:assert/strict';
import test from 'node:test';

import reducer, { agentActions as actions, initialState } from '~/store/slices/agentSlice';

const run = (...list) => list.reduce(reducer, initialState);
const message = (id, from = 'customer', extra) => ({ id, from, text: `tin ${id}`, ...extra });
const session = (id, messages = []) => ({ id, customerName: id, issue: 'x', messages });
const start = (id, messages, autoOpen = true) => actions.sessionStarted({ session: session(id, messages), autoOpen });

test('khách mới tự mở khi chưa mở ai, khách sau thì báo số tin chưa trả lời', () => {
  const state = run(start('a'), start('b', [message(1, 'system'), message(2), message(3)]));
  assert.equal(state.current, 'a');
  assert.equal(state.sessions.find((item) => item.id === 'b').unread, 2);
});

test('điện thoại không tự mở khách', () => {
  assert.equal(run(start('a', [], false)).current, null);
});

test('nháp riêng từng khách, gửi xong chỉ xoá nháp của khách đó', () => {
  const state = run(start('a'), start('b'), actions.draftChanged({ sid: 'a', text: 'A' }), actions.draftChanged({ sid: 'b', text: 'B' }), actions.messageQueued({ sid: 'a', cid: '1', text: 'A' }));
  assert.deepEqual(state.drafts, { a: '', b: 'B' });
});

test('tin trùng bị bỏ, tin của khách đang không mở thì tăng số chưa đọc', () => {
  const received = actions.messageReceived({ sid: 'b', message: message(9) });
  const state = run(start('a'), start('b'), received, received);
  const other = state.sessions.find((item) => item.id === 'b');
  assert.deepEqual([other.messages.length, other.unread], [1, 1]);
  assert.equal(reducer(state, actions.sessionSelected('b')).sessions.find((item) => item.id === 'b').unread, 0);
});

test('vào lại sau rớt mạng: giữ khách đang mở, phiên đã đóng và tin chưa gửi', () => {
  const state = run(
    start('a'), start('b'), start('c'),
    actions.sessionChanged({ sid: 'c', changes: { closed: 'Đã đóng' } }),
    actions.messageQueued({ sid: 'a', cid: '1' }), actions.messageQueued({ sid: 'a', cid: '2' }),
    actions.loggedIn({ me: {}, maxSessions: 3, autoOpen: true, sessions: [session('b'), session('a', [message(1, 'agent', { cid: '1' })])] }),
  );
  assert.equal(state.current, 'a');
  assert.deepEqual(state.sessions.map((item) => item.id), ['b', 'a', 'c']);
  assert.deepEqual(state.outbox, [{ sid: 'a', cid: '2' }]);
});

test('quản lý xem chat: tin mới vào cuộc đang xem, tin trùng và tin cuộc khác thì bỏ', () => {
  const watch = actions.chatWatched(session('a', [message(1)]));
  const received = actions.messageReceived({ sid: 'a', message: message(2) });
  const state = run(watch, received, received, actions.messageReceived({ sid: 'b', message: message(3) }));
  assert.deepEqual(state.watched.messages.map((item) => item.id), [1, 2]);
  assert.equal(reducer(state, actions.chatWatched(null)).watched, null);
});

test('tải lại trang: khách không mở vẫn còn số tin chưa xem, khách đang mở thì không', () => {
  const messages = [message(1), message(2, 'agent'), message(3), message(4)];
  const sessions = [{ ...session('a', messages), seenByAgent: 1 }, { ...session('b', messages), seenByAgent: 1 }];
  const state = run(actions.loggedIn({ me: {}, maxSessions: 3, autoOpen: true, sessions }));
  assert.deepEqual(state.sessions.map((item) => item.unread), [0, 2]);
});
