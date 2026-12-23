import assert from 'node:assert/strict';
import test from 'node:test';

import { shouldReload } from '~/components/common/errorBoundary/shouldReload';

test('trang lỗi thì tự tải lại một lần, vừa tải lại mà lỗi tiếp thì dừng', () => {
  const crashAt = (at) => JSON.stringify({ at });
  assert.equal(shouldReload(null, 50000), true);
  assert.equal(shouldReload(crashAt(49000), 50000), false);
  assert.equal(shouldReload(crashAt(10000), 50000), true);
});
