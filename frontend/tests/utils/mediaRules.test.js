import assert from 'node:assert/strict';
import test from 'node:test';

import { ACCEPT_MEDIA, attachmentLabel, checkMediaFile, formatBytes } from '~/utils/mediaRules';

const MB = 1024 * 1024;

test('ảnh và video đúng loại, đúng cỡ thì gửi được', () => {
  assert.deepEqual(checkMediaFile({ type: 'image/png', size: 2 * MB }), { kind: 'image' });
  assert.deepEqual(checkMediaFile({ type: 'video/mp4', size: 20 * MB }), { kind: 'video' });
  assert.deepEqual(checkMediaFile({ type: 'image/jpeg', size: 5 * MB }), { kind: 'image' }); // đúng bằng mức thì vẫn được
});

test('sai loại, file trống, quá cỡ thì báo đúng câu', () => {
  assert.match(checkMediaFile({ type: 'application/pdf', size: 10 }).error, /Chỉ gửi được/);
  assert.match(checkMediaFile({ type: 'video/quicktime', size: 10 }).error, /Chỉ gửi được/);
  assert.equal(checkMediaFile({ type: 'image/png', size: 0 }).error, 'File trống');
  assert.equal(checkMediaFile({ type: 'image/png', size: 5 * MB + 1 }).error, 'Ảnh quá lớn (tối đa 5 MB)');
  assert.equal(checkMediaFile({ type: 'video/webm', size: 25 * MB + 1 }).error, 'Video quá lớn (tối đa 25 MB)');
});

test('hộp chọn file chỉ nhận đúng 6 loại', () => {
  assert.equal(ACCEPT_MEDIA.split(',').length, 6);
  assert.ok(ACCEPT_MEDIA.includes('video/mp4'));
});

test('ghi dung lượng dễ đọc, kiểu Việt Nam', () => {
  assert.equal(formatBytes(500), '500 B');
  assert.equal(formatBytes(2048), '2 KB');
  assert.equal(formatBytes(13 * MB), '13,0 MB');
  assert.equal(attachmentLabel('video'), '🎬 Video');
  assert.equal(attachmentLabel('image'), '📷 Ảnh');
});
