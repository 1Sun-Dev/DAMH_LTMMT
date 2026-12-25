import assert from 'node:assert/strict';
import test from 'node:test';

import { getReceipt } from '~/components/common/messageList/getReceipt';
import { getUnseenId } from '~/services/getUnseenId';

const messages = [{ id: 1, from: 'customer' }, { id: 2, from: 'agent' }, { id: 3, from: 'customer' }];

test('chỉ báo đã xem khi bên kia có tin mới hơn mốc cũ', () => {
  assert.equal(getUnseenId({ messages, seenByAgent: 0 }, 'agent'), 3);
  assert.equal(getUnseenId({ messages, seenByAgent: 3 }, 'agent'), 0);
  assert.equal(getUnseenId({ messages, seenByCustomer: 1 }, 'customer'), 2);
  assert.equal(getUnseenId({ messages: [] }, 'customer'), 0);
});

test('tin cuối của mình hiện Đã gửi, bên kia đọc rồi thì Đã xem', () => {
  assert.deepEqual(getReceipt(messages, 'customer', 2), { id: 3, label: 'Đã gửi' });
  assert.deepEqual(getReceipt(messages, 'customer', 3), { id: 3, label: 'Đã xem' });
  assert.equal(getReceipt(messages, 'agent', undefined), null);
  assert.equal(getReceipt([], 'agent', 0), null);
});
