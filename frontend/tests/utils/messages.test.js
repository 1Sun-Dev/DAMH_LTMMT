import assert from 'node:assert/strict';
import test from 'node:test';

import { canRecall, describeMessage, searchMessages } from '~/utils/messages';
import { listReactions } from '~/utils/reactions';

test('tìm không dấu, cả cuộc cũ, bỏ tin hệ thống và tin đã thu hồi', () => {
  const sessions = [
    { id: 'a', messages: [{ id: 1, from: 'customer', text: 'Đổi gói CƯỚC' }, { id: 2, from: 'system', text: 'gói cước' }] },
    { id: 'b', messages: [{ id: 1, from: 'agent', text: 'goi cuoc moi' }, { id: 2, from: 'agent', text: 'gói cước', recalled: true }] },
  ];
  assert.deepEqual(searchMessages(sessions, ' doi goi '), ['a-1']);
  assert.deepEqual(searchMessages(sessions, 'gói cước'), ['a-1', 'b-1']);
  assert.deepEqual(searchMessages(sessions, '  '), []);
});

test('chỉ thu hồi được tin của mình, không gồm câu mở đầu và tin của nhân viên trước', () => {
  const message = { id: 5, from: 'agent', cid: 'x' };
  assert.equal(canRecall(message, 'agent'), true);
  assert.equal(canRecall(message, 'customer'), false);
  assert.equal(canRecall(message, 'agent', 5), false);
  assert.equal(canRecall({ id: 1, from: 'customer' }, 'customer'), false);
});

test('dòng tóm tắt: tin thu hồi không lộ chữ, tin có file thì ghi loại file', () => {
  assert.equal(describeMessage({ text: '', recalled: true }), 'Tin nhắn đã được thu hồi');
  assert.equal(describeMessage({ text: '', attachment: { kind: 'image' } }), '📷 Ảnh');
  assert.equal(describeMessage({ text: 'chào' }), 'chào');
});

test('hai bên thả giống nhau thì gộp một hình', () => {
  assert.deepEqual(listReactions({ customer: 'like', agent: 'like' }).map(({ name, count }) => [name, count]), [['like', 2]]);
  assert.deepEqual(listReactions({ customer: 'haha', agent: 'heart' }).map(({ name }) => name), ['heart', 'haha']);
  assert.deepEqual(listReactions(), []);
});

test('thu hồi chỉ trong 24 giờ; tin bị quản lý gỡ có chữ riêng', async () => {
  const { RECALL_LIMIT_MS } = await import('~/utils/messages');
  const now = 1_000_000_000_000;
  const fresh = { id: 3, from: 'agent', cid: 'c', ts: now - 1000 };
  const old = { ...fresh, ts: now - RECALL_LIMIT_MS - 1 };
  assert.equal(canRecall(fresh, 'agent', 0, now), true);
  assert.equal(canRecall(old, 'agent', 0, now), false);
  assert.equal(describeMessage({ text: '', recalled: true, removedBy: 'manager' }), 'Tin nhắn đã bị quản lý gỡ');
});
