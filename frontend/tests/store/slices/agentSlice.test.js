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

test('gửi file: hiện tiến độ, lỗi thì giữ lại để gửi lại, tin có file tới thì bỏ bong bóng đang gửi', () => {
  const upload = { sid: 'a', cid: 'f1', kind: 'image', name: 'anh.png', size: 100 };
  let state = run(start('a'), actions.uploadStarted(upload), actions.uploadProgressed({ cid: 'f1', progress: 40 }));
  assert.deepEqual([state.uploads.length, state.uploads[0].progress, state.uploads[0].error], [1, 40, null]);

  state = reducer(state, actions.uploadFailed({ cid: 'f1', error: 'Ảnh quá lớn' }));
  assert.equal(state.uploads[0].error, 'Ảnh quá lớn');
  state = reducer(state, actions.uploadRetried('f1'));
  assert.deepEqual([state.uploads[0].error, state.uploads[0].progress], [null, 0]);

  const withFile = message(5, 'agent', { cid: 'f1', text: '', attachment: { id: 'x', kind: 'image' } });
  state = reducer(state, actions.messageReceived({ sid: 'a', message: withFile }));
  assert.equal(state.uploads.length, 0);
  assert.equal(state.sessions[0].messages[0].attachment.kind, 'image');
});

test('bấm Bỏ thì file đang gửi biến mất', () => {
  const state = run(actions.uploadStarted({ sid: 'a', cid: 'f2', kind: 'video', name: 'v.mp4', size: 1 }), actions.uploadDismissed('f2'));
  assert.deepEqual(state.uploads, []);
});

test('lưu profile: gộp vào me, câu báo riêng của hộp profile', () => {
  const state = run(
    actions.loggedIn({ me: { username: 'nv1', name: 'An', role: 'agent' }, sessions: [], departments: [], maxSessions: 3 }),
    actions.profileSaved({ name: 'An Nguyễn', phone: '0901', avatar: 'abc' }),
    actions.profileMessageChanged({ tone: 'ok', text: 'Đã lưu' }),
  );
  assert.deepEqual([state.me.username, state.me.name, state.me.avatar, state.me.role], ['nv1', 'An Nguyễn', 'abc', 'agent']);
  assert.equal(state.profileMessage.text, 'Đã lưu');
});

test('khách đổi profile: tên, ảnh, số điện thoại mới hiện ở phiên đó', () => {
  const state = run(start('a'), actions.sessionChanged({ sid: 'a', changes: { customerName: 'Lan Anh', customerAvatar: 'x', customerPhone: '0901' } }));
  assert.deepEqual([state.sessions[0].customerName, state.sessions[0].customerAvatar], ['Lan Anh', 'x']);
});

test('tin cũ của khách: cất theo phiên, dòng đã đóng của khách đó gộp vào, dòng đang mở xem thì giữ', () => {
  const closed = (sid) => actions.sessionChanged({ sid, changes: { closed: 'Đã đóng' } });
  const history = actions.customerHistoryLoaded({ sid: 'b', sessions: [{ id: 'a', messages: [message(1)] }] });
  const state = run(start('a'), start('b'), closed('a'), history);
  assert.equal(state.sessions.length, 2, 'đang mở xem a');
  const moved = [actions.sessionSelected('b'), history].reduce(reducer, state);
  assert.deepEqual(moved.sessions.map((item) => item.id), ['b']);
  assert.equal(moved.histories.b[0].id, 'a');
});

test('tin đổi (cảm xúc, thu hồi) thay đúng tin cũ, cả ở cuộc quản lý đang xem', () => {
  const recalled = message(1, 'customer', { text: '', recalled: true });
  const changed = actions.messageChanged({ sid: 'a', message: recalled });
  assert.deepEqual(run(start('a', [message(1), message(2)]), changed).sessions[0].messages, [recalled, message(2)]);
  const watching = run(actions.chatWatched(session('a', [message(1)])), changed, actions.sessionChanged({ sid: 'a', changes: { pinnedId: 1 } }));
  assert.deepEqual([watching.watched.messages[0].recalled, watching.watched.pinnedId], [true, 1]);
});

test('quản lý đang xem: tin nội bộ và trạng thái đang gõ vào đúng cuộc đang xem', () => {
  let state = run(actions.chatWatched({ id: 'w', customerName: 'Lan', messages: [], agent: 'nv1' }));
  state = reducer(state, actions.messageReceived({ sid: 'w', message: { id: 3, from: 'manager', internal: true, text: 'nhắc' } }));
  state = reducer(state, actions.sessionChanged({ sid: 'w', changes: { typing: true, agent: 'ql1' } }));
  assert.deepEqual([state.watched.messages[0].internal, state.watched.typing, state.watched.agent], [true, true, 'ql1']);
});

test('bị nhắc trả lời khách thì đánh dấu, mình trả lời rồi thì bỏ; thông báo của quản lý lưu đủ', () => {
  let state = run(start('a'), actions.sessionChanged({ sid: 'a', changes: { overdue: true } }));
  assert.equal(state.sessions[0].overdue, true);
  state = reducer(state, actions.messageReceived({ sid: 'a', message: message(7, 'agent') }));
  assert.equal(state.sessions[0].overdue, false);
  state = reducer(state, actions.announcementsLoaded([{ id: 'x', fromName: 'Lan', text: 'họp', ts: 1, read: false }]));
  assert.equal(state.announcements[0].text, 'họp');
});
