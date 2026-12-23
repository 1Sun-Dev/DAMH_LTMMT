import assert from 'node:assert/strict';
import test from 'node:test';

import { getAuthError } from '~/pages/login/helpers';
import { getHomePath } from '~/utils/routes';

test('form đăng ký chặt hơn form đăng nhập', () => {
  const form = { name: '', username: 'lan', password: 'ngan' };
  assert.equal(getAuthError(form, false), '');
  assert.match(getAuthError({ ...form, password: '' }, false), /mật khẩu/);
  assert.match(getAuthError(form, true), /họ tên/);
  assert.match(getAuthError({ ...form, name: 'Lan' }, true), /8 ký tự/);
  assert.match(getAuthError({ name: 'Lan', username: 'có dấu', password: 'matkhau-dai' }, true), /Tên đăng nhập/);
  assert.equal(getAuthError({ name: 'Lan', username: 'lan', password: 'matkhau-dai' }, true), '');
});

test('mỗi vai trò về đúng trang, khách giữ phòng đã chọn', () => {
  assert.equal(getHomePath('customer', '?phong=ky-thuat'), '/chat?phong=ky-thuat');
  assert.equal(getHomePath('customer'), '/chat');
  assert.equal(getHomePath('agent', '?phong=ky-thuat'), '/agent');
  assert.equal(getHomePath('manager'), '/agent');
});
