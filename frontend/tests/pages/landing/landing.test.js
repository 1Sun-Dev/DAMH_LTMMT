import assert from 'node:assert/strict';
import { test } from 'node:test';

import { BACKDROP } from '~/pages/landing/constants/backdrop';
import { DEMO_SCRIPTS, SCENE_DELAYS } from '~/pages/landing/constants/demoScripts';
import { LIFT } from '~/pages/landing/constants/motion';
import { SCREENS } from '~/pages/landing/constants/screens';
import { buildLiftVariants } from '~/pages/landing/helpers/buildLiftVariants';
import { canScroll } from '~/pages/landing/helpers/canScroll';
import { getDemoFrame } from '~/pages/landing/helpers/getDemoFrame';
import { stepIndex } from '~/pages/landing/helpers/stepIndex';

const script = DEMO_SCRIPTS['ky-thuat'];

test('lướt không vượt màn đầu và màn cuối', () => {
  assert.equal(stepIndex(0, -1, 7), 0);
  assert.equal(stepIndex(2, 1, 7), 3);
  assert.equal(stepIndex(6, 1, 7), 6);
});

test('màn có cảnh nào thì cảnh đó phải có nhịp', () => {
  SCREENS.filter((screen) => screen.scene).forEach((screen) => assert.ok(SCENE_DELAYS[screen.scene], screen.id));
});

test('màn nào cũng có nền', () => {
  SCREENS.forEach((screen) => assert.equal(BACKDROP[screen.id]?.length, 3, screen.id));
});

test('màn thấp thì cuộn hết mới sang màn khác', () => {
  const screen = { scrollHeight: 900, clientHeight: 600, scrollTop: 0 };
  assert.equal(canScroll(screen, 1), true);
  assert.equal(canScroll(screen, -1), false);
  assert.equal(canScroll({ ...screen, scrollTop: 300 }, 1), false);
  assert.equal(canScroll(undefined, 1), false);
});

test('lướt xuống thì bay lên, lướt ngược thì bay xuống', () => {
  const { exit } = buildLiftVariants(0, 3);
  assert.ok(exit(1).y < 0);
  assert.ok(exit(-1).y > 0);
});

test('mảng đi trước theo hướng bay phải vào trước', () => {
  const delay = (order, direction) => buildLiftVariants(order, 3).center(direction).transition.delay;
  assert.ok(delay(0, 1) < delay(2, 1));
  assert.ok(delay(2, -1) < delay(0, -1));
});

test('khoá cuộn đủ lâu để màn cũ đi hết và màn mới đứng yên', () => {
  assert.ok(LIFT.lockMs >= (LIFT.exit + LIFT.enter) * 1000);
});

test('khung chat mẫu diễn đúng từng cảnh', () => {
  assert.deepEqual([0, 1, 2].map((step) => getDemoFrame('queue', step, script).ticket), [3, 2, 1]);
  assert.equal(getDemoFrame('chat', 1, script).typing, true);
  assert.equal(getDemoFrame('offline', 1, script).messages.at(-1).pending, true);
  assert.equal(getDemoFrame('offline', 2, script).messages.at(-1).pending, false);
  assert.notEqual(getDemoFrame('transfer', 0, script).agent, getDemoFrame('transfer', 1, script).agent);
  assert.equal(getDemoFrame('rate', 5, script).stars, 5);
});
