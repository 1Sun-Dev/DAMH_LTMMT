import { Component } from 'react';

import { Button } from '~/components/ui/button';
import { shouldReload } from '~/components/common/errorBoundary/shouldReload';
import { LAST_CRASH } from '~/utils/storageKeys';

/**
 * Lưới an toàn cho cả trang: một component lỗi thì React gỡ sạch giao diện, người dùng chỉ thấy trang trắng.
 * Ở đây thay bằng việc tự tải lại một lần; vẫn lỗi thì báo rõ và để người dùng bấm.
 * React chỉ cho bắt lỗi render bằng class, chưa có hook tương đương.
 */
export default class ErrorBoundary extends Component {
  state = { error: null };

  static getDerivedStateFromError(error) {
    return { error };
  }

  componentDidCatch(error) {
    const reload = shouldReload(sessionStorage.getItem(LAST_CRASH), Date.now());
    // Tải lại là mất Console, nên giữ nội dung lỗi để còn tìm nguyên nhân
    sessionStorage.setItem(LAST_CRASH, JSON.stringify({ at: Date.now(), path: location.pathname, text: String(error?.stack ?? error) }));
    if (reload) location.reload();
  }

  render() {
    const { error } = this.state;
    if (!error) return this.props.children;
    return (
      <div role="alert" className="grid h-dvh place-content-center justify-items-center gap-4 px-5 text-center">
        <p className="text-ui text-fg-muted">Trang gặp lỗi: {String(error.message ?? error)}</p>
        <Button onClick={() => location.reload()}>Tải lại trang</Button>
      </div>
    );
  }
}
