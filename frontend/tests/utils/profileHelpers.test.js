import assert from 'node:assert/strict';
import test from 'node:test';

import { checkNewPassword } from '~/utils/checkNewPassword';
import { formatContact } from '~/utils/formatContact';
import { ACCEPT_IMAGES, checkAvatarFile } from '~/utils/mediaRules';

const MB = 1024 * 1024;

test('ảnh đại diện: chỉ ảnh, tối đa 2 MB', () => {
  assert.equal(checkAvatarFile({ type: 'image/png', size: 2 * MB }), null);
  assert.match(checkAvatarFile({ type: 'video/mp4', size: 10 }), /phải là ảnh/);
  assert.equal(checkAvatarFile({ type: 'image/jpeg', size: 2 * MB + 1 }), 'Ảnh đại diện quá lớn (tối đa 2 MB)');
  assert.ok(!ACCEPT_IMAGES.includes('video'));
});

test('dòng liên hệ bỏ phần chưa nhập', () => {
  assert.equal(formatContact('0901 234 567', 'lan@gmail.com'), '☎ 0901 234 567 · ✉ lan@gmail.com');
  assert.equal(formatContact('', 'lan@gmail.com'), '✉ lan@gmail.com');
  assert.equal(formatContact('', ''), '');
  assert.equal(formatContact(undefined, undefined), '');
});

test('mật khẩu mới phải đủ dài và gõ lại giống nhau', () => {
  assert.equal(checkNewPassword('ngan', 'ngan'), 'Mật khẩu mới phải từ 8 ký tự');
  assert.equal(checkNewPassword('matkhau-moi', 'matkhau-moj'), 'Hai lần nhập mật khẩu mới không giống nhau');
  assert.equal(checkNewPassword('matkhau-moi', 'matkhau-moi'), '');
});

test('truyền className đổi cỡ thì cỡ mới thắng cỡ mặc định', async () => {
  const { cn } = await import('~/utils/cn');
  assert.equal(cn('size-control', 'size-20'), 'size-20');
  assert.equal(cn('size-control text-ui', 'text-page-title'), 'size-control text-page-title');
});
