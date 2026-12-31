import assert from 'node:assert/strict';
import test from 'node:test';

import { makeManagerClient } from '~/services/managerClient';
import { agentActions } from '~/store/slices/agentSlice';
import reducer, { initialState, managerActions as actions } from '~/store/slices/managerSlice';

test('lưu xong form nào thì chỉ số của form đó tăng', () => {
  let state = reducer(initialState, actions.formSaved('staff'));
  state = reducer(state, actions.formSaved('staff'));
  state = reducer(state, actions.formSaved('hours'));
  assert.deepEqual(state.saved, { staff: 2, hours: 1 });
});

test('đăng xuất thì xoá sạch số liệu của quản lý', () => {
  const state = reducer(initialState, actions.auditLoaded([{ text: 'x' }]));
  assert.equal(reducer(state, agentActions.loginShown()), initialState);
});

test('server báo saved: đánh dấu form đã xong và hiện câu báo', () => {
  const dispatched = [];
  const sent = [];
  const notices = [];
  const client = makeManagerClient({ dispatch: (action) => dispatched.push(action), command: (message) => sent.push(message), notify: (text) => notices.push(text) });
  client.commands.blockCustomer('lan', 'spam');
  assert.deepEqual(sent, [{ type: 'customer_block', username: 'lan', reason: 'spam' }]);
  client.handlers.saved({ kind: 'customer', message: 'Đã chặn' });
  assert.deepEqual(dispatched, [actions.formSaved('customer')]);
  assert.deepEqual(notices, ['Đã chặn']);
});

test('quản lý: danh sách thông báo đã gửi kèm ai đã đọc', () => {
  const item = { id: 'x', targetLabel: 'Phòng Tư vấn', text: 'họp', total: 2, readNames: ['An'], unreadNames: ['Bình'] };
  const state = reducer(initialState, actions.sentAnnouncementsLoaded([item]));
  assert.equal(state.sentAnnouncements[0].readNames[0], 'An');
});

test('quản lý: danh sách câu hỏi thường gặp của bot', () => {
  const state = reducer(initialState, actions.faqsLoaded([{ id: 'f', keywords: 'phí ship', answer: 'Miễn phí' }]));
  assert.equal(state.faqs[0].keywords, 'phí ship');
});
