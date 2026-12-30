import assert from 'node:assert/strict';
import test from 'node:test';

import reducer, { customerActions as actions, getViewedDepartment, getViewedSession, initialState } from '~/store/slices/customerSlice';

const run = (...list) => list.reduce(reducer, initialState);
const message = (id, extra) => ({ id, from: 'customer', text: `tin ${id}`, ...extra });
const load = (id, department, extra) => actions.sessionLoaded({ id, department, status: 'active', messages: [], ...extra });
const receive = (sid, item) => actions.messageReceived({ sid, message: item });
const find = (state, id) => state.sessions.find((session) => session.id === id);
// Khách đang chat Tư vấn (a) và Kỹ thuật (b), màn đang mở Tư vấn
const twoRooms = [load('a', 'tu-van'), load('b', 'ky-thuat')];

test('nạp lại phiên thì bỏ khỏi outbox tin server đã có', () => {
  const state = run(actions.messageQueued({ sid: 'a', cid: '1' }), actions.messageQueued({ sid: 'a', cid: '2' }), load('a', 'tu-van', { messages: [message(1, { cid: '1' })] }));
  assert.deepEqual(state.outbox, [{ sid: 'a', cid: '2' }]);
  assert.equal(state.view, 'ready');
});

test('nhận hai lần cùng một tin chỉ hiện một lần và xoá khỏi outbox', () => {
  const received = receive('a', message(1, { cid: '1' }));
  const state = run(...twoRooms, actions.messageQueued({ sid: 'a', cid: '1' }), received, received);
  assert.equal(find(state, 'a').messages.length, 1);
  assert.deepEqual(state.outbox, []);
});

test('nhân viên trả lời thì tắt dòng đang gõ', () => {
  const state = run(...twoRooms, actions.sessionChanged({ sid: 'a', changes: { typing: true } }), receive('a', message(1, { from: 'agent' })));
  assert.equal(find(state, 'a').typing, false);
});

test('đổi phòng chỉ là chuyển xem: cuộc cũ vẫn mở, quay lại vẫn đúng cuộc đó', () => {
  const away = run(...twoRooms, actions.departmentChosen('ky-thuat'));
  assert.equal(getViewedSession(away).id, 'b');
  assert.equal(find(away, 'a').status, 'active');
  assert.equal(getViewedSession(reducer(away, actions.departmentChosen('tu-van'))).id, 'a');
  assert.equal(getViewedSession(reducer(away, actions.departmentChosen('bao-hanh'))), undefined, 'phòng chưa chat thì ra khung trống');
});

test('nhân viên nhắn ở phòng không xem thì đếm chưa đọc, mở phòng đó là hết', () => {
  const state = run(...twoRooms, receive('b', message(1, { from: 'agent' })), receive('a', message(1, { from: 'agent' })));
  assert.equal(find(state, 'b').unread, 1);
  assert.equal(find(state, 'a').unread, 0);
  assert.equal(find(reducer(state, actions.departmentChosen('ky-thuat')), 'b').unread, 0);
});

test('nối lại mạng: tính cả tin lỡ mất, bỏ cuộc server đã đóng', () => {
  const agentMessage = message(1, { from: 'agent' });
  const online = (openIds) => actions.signedIn({ account: { username: 'lan' }, openIds, hasSession: true });
  const state = run(...twoRooms, actions.messageQueued({ sid: 'a', cid: '1' }), online(['b']), load('b', 'ky-thuat', { messages: [agentMessage] }));
  assert.deepEqual(state.sessions.map((session) => session.id), ['b']);
  assert.deepEqual(state.outbox, []);
  const kept = run(...twoRooms, online(['a', 'b']), load('b', 'ky-thuat', { messages: [agentMessage] }));
  assert.equal(find(kept, 'b').unread, 1);
});

test('chữ đang gõ giữ riêng từng phòng, gửi xong thì chỉ xoá của phòng đang xem', () => {
  const state = run(...twoRooms, actions.draftChanged({ department: 'tu-van', text: 'x' }), actions.draftChanged({ department: 'ky-thuat', text: 'y' }), actions.messageQueued({ sid: 'a', cid: '1' }));
  assert.deepEqual(state.drafts, { 'tu-van': '', 'ky-thuat': 'y' });
});

test('xem xong cuộc đã kết thúc rồi sang phòng khác thì lần sau là khung mới', () => {
  const ended = actions.sessionChanged({ sid: 'a', changes: { status: 'ended' } });
  assert.equal(getViewedSession(run(...twoRooms, ended)).id, 'a', 'chưa đi đâu thì vẫn thấy để chấm sao');
  const back = run(...twoRooms, ended, actions.departmentChosen('ky-thuat'), actions.departmentChosen('tu-van'));
  assert.equal(getViewedSession(back), undefined);
  const again = run(...twoRooms, ended, actions.sessionClosed('a'));
  assert.equal(getViewedSession(again), undefined, 'bấm Bắt đầu phiên mới thì ở lại đúng phòng');
});

test('nhân viên chuyển khách sang phòng khác thì màn đi theo', () => {
  const state = run(load('a', 'tu-van'), actions.sessionChanged({ sid: 'a', changes: { department: 'bao-hanh', status: 'waiting' } }));
  assert.equal(getViewedDepartment(state), 'bao-hanh');
  assert.equal(getViewedSession(state).id, 'a');
});

test('chưa chọn phòng hoặc mã lạ thì theo cuộc chat gần nhất, không có thì phòng đầu tiên', () => {
  const departments = actions.departmentsLoaded({ items: [{ id: 'tu-van' }, { id: 'ky-thuat' }] });
  assert.equal(getViewedDepartment(run(departments)), 'tu-van');
  assert.equal(getViewedDepartment(run(departments, actions.departmentChosen('khong-co'))), 'tu-van');
  assert.equal(getViewedDepartment(run(departments, load('b', 'ky-thuat'))), 'ky-thuat');
  assert.equal(getViewedDepartment(initialState), '', 'danh sách chưa về');
});

test('hết hạn đăng nhập thì xoá sạch dữ liệu người trước và báo lý do', () => {
  const history = actions.historyLoaded({ department: 'tu-van', sessions: [{ id: 'z' }] });
  const state = run(...twoRooms, history, actions.departmentChosen('ky-thuat'), actions.messageQueued({ sid: 'b', cid: '1' }), actions.authShown('Hết hạn'));
  assert.deepEqual([state.view, state.account, state.department, state.sessions, state.outbox, state.history.sessions, state.authReason], ['auth', null, '', [], [], [], 'Hết hạn']);
});

test('khách gửi ảnh: tiến độ lên dần, tin có ảnh tới thì bỏ bong bóng đang gửi', () => {
  const upload = { sid: 'a', cid: 'f1', kind: 'image', name: 'loi.jpg', size: 100 };
  let state = run(...twoRooms, actions.uploadStarted(upload), actions.uploadProgressed({ cid: 'f1', progress: 75 }));
  assert.equal(state.uploads[0].progress, 75);
  state = reducer(state, receive('a', message(3, { cid: 'f1', text: '', attachment: { id: 'x', kind: 'image' } })));
  assert.deepEqual(state.uploads, []);
  assert.equal(find(state, 'a').messages[0].attachment.id, 'x');
});

test('đang vào hàng đợi thì giữ đúng vấn đề vừa gửi để hiện tạm, kể cả vấn đề tự đặt khi chỉ gửi ảnh', () => {
  const state = run(actions.joinStarted('📷 Ảnh'));
  assert.deepEqual([state.joining, state.joiningText], [true, '📷 Ảnh']);
  assert.equal(run(actions.joinStarted()).joiningText, '');
});

test('lưu profile của khách: gộp vào account', () => {
  const signed = actions.signedIn({ account: { username: 'khach1', name: 'Lan', phone: '', email: '', avatar: null }, openIds: [], hasSession: false });
  const state = run(signed, actions.profileSaved({ name: 'Lan Anh', email: 'lan@gmail.com' }));
  assert.deepEqual([state.account.username, state.account.name, state.account.email], ['khach1', 'Lan Anh', 'lan@gmail.com']);
});
