import { useEffect } from 'react';

/** Đặt chữ trên tab trình duyệt. */
export function useDocumentTitle(title) {
  useEffect(() => {
    document.title = title;
  }, [title]);
}
