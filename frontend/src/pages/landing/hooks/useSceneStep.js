import { useReducedMotion } from 'framer-motion';
import { useEffect, useState } from 'react';

import { SCENE_DELAYS } from '~/pages/landing/constants/demoScripts';

/** Đếm nhịp của cảnh đang diễn. Người dùng tắt hiệu ứng thì nhảy thẳng tới nhịp cuối. */
export function useSceneStep(scene) {
  const reduceMotion = useReducedMotion();
  const [state, setState] = useState({ scene, step: 0 });

  useEffect(() => {
    let elapsed = 0;
    const timers = SCENE_DELAYS[scene].map((delay, index) => {
      elapsed += delay;
      return setTimeout(() => setState({ scene, step: index + 1 }), elapsed);
    });
    return () => timers.forEach(clearTimeout);
  }, [scene]);

  if (reduceMotion) return SCENE_DELAYS[scene].length;
  return state.scene === scene ? state.step : 0;
}
