import { useCallback, useEffect, useRef, useState } from 'react';

import { LIFT, STEP_KEYS, SWIPE_STEP_PX, WHEEL_STEP_PX } from '~/pages/landing/constants/motion';
import { canScroll } from '~/pages/landing/helpers/canScroll';
import { stepIndex } from '~/pages/landing/helpers/stepIndex';

const TYPING_TAGS = ['INPUT', 'TEXTAREA', 'SELECT'];
const activeScreen = () => [...document.querySelectorAll('[data-screen]')].pop();

/** Mỗi nhịp lăn chuột, vuốt hay bấm phím đi đúng một màn. Trang không cuộn thật. */
export function useStepNavigation(count) {
  const [state, setState] = useState({ index: 0, direction: 1 });
  const indexRef = useRef(0);
  const lockUntil = useRef(0);

  const goTo = useCallback((target) => {
    const from = indexRef.current;
    if (target === from || performance.now() < lockUntil.current) return;
    indexRef.current = target;
    lockUntil.current = performance.now() + LIFT.lockMs;
    setState({ index: target, direction: target > from ? 1 : -1 });
  }, []);

  const step = useCallback((delta) => goTo(stepIndex(indexRef.current, delta, count)), [count, goTo]);

  useEffect(() => {
    let wheelSum = 0;
    let touch = null;

    const onWheel = (event) => {
      if (event.ctrlKey) return; // Ctrl + lăn là phóng to trang
      const now = performance.now();
      if (now < lockUntil.current) {
        lockUntil.current = Math.max(lockUntil.current, now + LIFT.idleMs);
        wheelSum = 0;
        return;
      }
      if (canScroll(activeScreen(), event.deltaY)) return;
      wheelSum += event.deltaY;
      if (Math.abs(wheelSum) < WHEEL_STEP_PX) return;
      step(Math.sign(wheelSum));
      wheelSum = 0;
    };
    const onTouchStart = (event) => {
      const screen = activeScreen();
      touch = { y: event.touches[0].clientY, down: canScroll(screen, 1), up: canScroll(screen, -1) };
    };
    const onTouchEnd = (event) => {
      if (!touch) return;
      const distance = touch.y - event.changedTouches[0].clientY;
      const stillScrolling = distance > 0 ? touch.down : touch.up;
      touch = null;
      if (Math.abs(distance) >= SWIPE_STEP_PX && !stillScrolling) step(Math.sign(distance));
    };
    const onKeyDown = (event) => {
      const { key, target } = event;
      if (event.altKey || event.ctrlKey || event.metaKey || TYPING_TAGS.includes(target.tagName)) return;
      if (key === ' ' && target.closest('a, button')) return;
      if (key === 'Home') goTo(0);
      else if (key === 'End') goTo(count - 1);
      else if (!STEP_KEYS[key]) return;
      else if (canScroll(activeScreen(), STEP_KEYS[key])) activeScreen().scrollBy({ top: STEP_KEYS[key] * 200 });
      else step(STEP_KEYS[key]);
      event.preventDefault();
    };

    const listeners = { wheel: onWheel, touchstart: onTouchStart, touchend: onTouchEnd, keydown: onKeyDown };
    Object.entries(listeners).forEach(([name, handler]) => window.addEventListener(name, handler, { passive: name !== 'keydown' }));
    return () => Object.entries(listeners).forEach(([name, handler]) => window.removeEventListener(name, handler));
  }, [count, goTo, step]);

  return { ...state, goTo };
}
