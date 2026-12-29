import { useEffect, useState } from 'react';

import { loadMedia } from '~/services/mediaClient';

/**
 * Địa chỉ blob: của một ảnh/video để gán vào <img>/<video>. enabled = false thì chưa tải (video chờ người bấm xem).
 * Trả về { url, failed }. url = null nghĩa là đang tải hoặc chưa tải.
 */
export function useMediaUrl(viewer, fileId, enabled) {
  const [state, setState] = useState({ url: null, failed: false });

  useEffect(() => {
    setState({ url: null, failed: false }); // đổi sang file khác (ví dụ vừa đổi ảnh đại diện) thì bỏ ảnh cũ
    if (!enabled) return undefined;
    let alive = true; // component đã gỡ khỏi màn thì thôi, không setState nữa
    loadMedia(viewer, fileId)
      .then((url) => alive && setState({ url, failed: false }))
      .catch(() => alive && setState({ url: null, failed: true }));
    return () => {
      alive = false;
    };
  }, [viewer, fileId, enabled]);

  return state;
}
