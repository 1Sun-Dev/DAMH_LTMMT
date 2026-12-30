import { useCallback, useEffect, useState } from 'react';

const HIGHLIGHT_MS = 2000;

/** Nhảy tới một tin rồi viền sáng tin đó một lúc. key lấy từ messageKey(). */
export function useJump() {
  const [target, setTarget] = useState(null); // { key }: object mới mỗi lần, nên bấm lại cùng một tin vẫn nhảy

  useEffect(() => {
    if (!target) return undefined;
    document.getElementById(`message-${target.key}`)?.scrollIntoView({ block: 'center' });
    const timer = setTimeout(() => setTarget(null), HIGHLIGHT_MS);
    return () => clearTimeout(timer);
  }, [target]);

  const jump = useCallback((key) => setTarget({ key }), []);
  return { focused: target?.key, jump };
}
