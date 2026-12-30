import { useEffect, useLayoutEffect, useRef } from 'react';

const NEAR = 80;

/**
 * Giữ tin cuối trong tầm mắt: đang ở cuối thì cuộn theo tin mới, đang đọc tin cũ thì để yên.
 * contentKey đổi khi có tin mới / đang gõ / phiên đóng; sentCount đổi khi chính mình vừa gửi (luôn cuộn).
 */
export function useStickToBottom(contentKey, sentCount) {
  const box = useRef(null);
  const nearBottom = useRef(true);
  const height = useRef(0);

  useLayoutEffect(() => {
    if (nearBottom.current) box.current.scrollTop = box.current.scrollHeight;
  }, [contentKey]);

  useLayoutEffect(() => {
    box.current.scrollTop = box.current.scrollHeight;
  }, [sentCount]);

  // Khung thấp đi (bảng chấm sao hiện ra, bàn phím điện thoại mở) thì vẫn giữ tin cuối
  useEffect(() => {
    const el = box.current;
    const watcher = new ResizeObserver(() => {
      height.current = el.clientHeight;
      if (nearBottom.current) el.scrollTop = el.scrollHeight;
    });
    watcher.observe(el);
    return () => watcher.disconnect();
  }, []);

  const onScroll = () => {
    const el = box.current;
    if (el.clientHeight !== height.current) return; // khung vừa đổi cỡ, không phải người dùng cuộn
    nearBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < NEAR;
  };

  /** Ảnh tải xong mới có chiều cao, đẩy tin cuối xuống khỏi khung: đang ở cuối thì cuộn theo. */
  const onLoadCapture = () => {
    if (nearBottom.current) box.current.scrollTop = box.current.scrollHeight;
  };

  return { box, onScroll, onLoadCapture };
}
