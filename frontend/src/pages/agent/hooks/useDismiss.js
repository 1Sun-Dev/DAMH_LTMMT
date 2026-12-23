import { useEffect, useRef } from 'react';

/** Đóng menu khi bấm ra ngoài hoặc nhấn Escape. Gắn ref trả về vào khung chứa menu. */
export function useDismiss(open, onDismiss) {
  const root = useRef(null);
  useEffect(() => {
    if (!open) return undefined;
    const onPointerDown = (event) => {
      if (!root.current.contains(event.target)) onDismiss();
    };
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onDismiss();
    };
    document.addEventListener('pointerdown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('pointerdown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open, onDismiss]);
  return root;
}
