import assert from 'node:assert/strict';
import test from 'node:test';

import { makeProfileClient } from '~/services/profileClient';

/** Client giả: ghi lại tin đã gửi và action đã dispatch. */
function setup(connected = true) {
  const sent = [];
  const dispatched = [];
  let token = 'cu';
  const actions = {
    profileSaved: (payload) => ({ type: 'saved', payload }),
    profileMessageChanged: (payload) => ({ type: 'message', payload }),
  };
  const socket = { send: (message) => (connected ? sent.push(message) > 0 : false) };
  const client = makeProfileClient({ socket, dispatch: (action) => dispatched.push(action), actions, getToken: () => token, setToken: (value) => { token = value; } });
  return { client, sent, dispatched, getToken: () => token };
}

test('lưu thông tin: gửi đúng lệnh, server trả về thì cập nhật và báo đã lưu', () => {
  const { client, sent, dispatched } = setup();
  client.save({ name: 'Lan', phone: '', email: '' });
  assert.deepEqual(sent[0], { type: 'profile_update', name: 'Lan', phone: '', email: '' });
  client.handlers.profile_saved({ profile: { name: 'Lan' } });
  assert.deepEqual(dispatched.map((action) => action.type), ['saved', 'message']);
  assert.equal(dispatched[1].payload.tone, 'ok');
});

test('lỗi khi đang chờ thì hiện trong hộp profile, không chờ gì thì để màn chat báo', () => {
  const { client, dispatched } = setup();
  assert.equal(client.handleError('lỗi khác'), false);
  client.changePassword('cu', 'moi-12345');
  assert.equal(client.handleError('Mật khẩu hiện tại không đúng'), true);
  assert.deepEqual(dispatched.at(-1).payload, { tone: 'error', text: 'Mật khẩu hiện tại không đúng' });
  assert.equal(client.handleError('lỗi sau đó'), false); // mỗi lần chờ chỉ nhận một lỗi
});

test('đổi mật khẩu xong thì cất token mới', () => {
  const { client, getToken } = setup();
  client.changePassword('cu', 'moi-12345');
  client.handlers.password_changed({ token: 'moi' });
  assert.equal(getToken(), 'moi');
});

test('mất mạng thì báo ngay, không treo chờ', () => {
  const { client, dispatched } = setup(false);
  client.removeAvatar();
  assert.equal(dispatched.at(-1).payload.tone, 'error');
  assert.equal(client.handleError('x'), false);
});

test('ảnh đại diện sai loại bị chặn trước khi gửi', async () => {
  const { client, dispatched } = setup();
  await client.uploadAvatar({ type: 'video/mp4', size: 10 });
  assert.match(dispatched.at(-1).payload.text, /phải là ảnh/);
});
