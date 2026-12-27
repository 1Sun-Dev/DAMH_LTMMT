import { Squares2X2Icon } from '@heroicons/react/24/outline';
import { useCallback, useState } from 'react';

import { useDismiss } from '~/pages/agent/hooks';

/** Ký hiệu nhỏ kèm số phòng: khách này đang nhắn nhiều phòng. Rê chuột vào (điện thoại thì bấm) là thấy những phòng nào. */
export default function MultiRoomMark({ roomNames }) {
  const [open, setOpen] = useState(false);
  const close = useCallback(() => setOpen(false), []);
  const root = useDismiss(open, close);
  const text = `Đang nhắn ${roomNames.length} phòng: ${roomNames.join(', ')}`;

  // Chạm trên điện thoại cũng sinh ra sự kiện rê, nên chỉ nghe chuột thật
  const onHover = (event, next) => {
    if (event.pointerType === 'mouse') setOpen(next);
  };

  return (
    <div ref={root} className="relative shrink-0" onPointerEnter={(event) => onHover(event, true)} onPointerLeave={(event) => onHover(event, false)}>
      <button type="button" aria-label={text} aria-expanded={open} onClick={() => setOpen(true)} className="flex min-h-control min-w-control items-center justify-end gap-1 text-label font-semibold text-primary-deep">
        <Squares2X2Icon className="size-4" aria-hidden="true" />
        {roomNames.length}
      </button>
      {open && <p className="absolute right-0 top-full z-10 w-max max-w-menu rounded-input border border-line bg-surface px-4 py-2 text-label shadow-menu">{text}</p>}
    </div>
  );
}
