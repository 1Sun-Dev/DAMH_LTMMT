import { ArrowUturnLeftIcon, FaceSmileIcon } from '@heroicons/react/24/outline';
import { useCallback, useState } from 'react';

import { useDismiss } from '~/hooks/useDismiss';
import { cn } from '~/utils/cn';
import { REACTIONS } from '~/utils/reactions';

const ICON = 'grid size-8 place-items-center rounded-pill text-fg-muted hover:bg-hover hover:text-heading';
const ITEM = 'block w-full px-4 py-2 text-left text-ui -outline-offset-2 hover:bg-hover';
const MENU_HEIGHT = 230; // menu cao khoảng này; phía trên không đủ chỗ thì mở xuống dưới
const MENU_WIDTH = 232; // 6 nút 32px, 5 khe 4px, lề và viền
const EDGE = 8; // cách mép khung chat

/**
 * Hai nút cạnh bong bóng, rê chuột vào tin thì hiện: Trả lời, và menu (cảm xúc, trả lời, ghim, thu hồi).
 * Điện thoại không rê chuột được nên luôn hiện nút menu. myReaction = cảm xúc mình đã thả, bấm lại là bỏ.
 */
export default function MessageActions({ own, pinned, myReaction, onReact, onReply, onPin, onRecall, onRemove }) {
  const [open, setOpen] = useState(false);
  const [place, setPlace] = useState({ below: false, left: 0 });
  const close = useCallback(() => setOpen(false), []);
  const root = useDismiss(open, close);

  const toggle = (event) => {
    const button = event.currentTarget.getBoundingClientRect();
    const list = event.currentTarget.closest('[role=log]').getBoundingClientRect();
    // Tin dài trên điện thoại chạm gần mép, nên kéo menu vào cho nằm trọn trong khung
    const x = Math.max(list.left + EDGE, Math.min(button.left, list.right - EDGE - MENU_WIDTH));
    setPlace({ below: button.top - list.top < MENU_HEIGHT, left: x - root.current.getBoundingClientRect().left });
    setOpen(!open);
  };

  const run = (action) => () => {
    close();
    action();
  };

  return (
    <div
      ref={root}
      className={cn(
        'absolute top-1/2 flex -translate-y-1/2 opacity-0 focus-within:opacity-100 group-hover:opacity-100 [@media(hover:none)]:opacity-100',
        own ? 'right-full mr-1 flex-row-reverse' : 'left-full ml-1',
        open && 'z-10 opacity-100',
      )}
    >
      <button type="button" aria-label="Trả lời tin này" title="Trả lời" onClick={onReply} className={cn(ICON, '[@media(hover:none)]:hidden')}>
        <ArrowUturnLeftIcon className="size-4" aria-hidden="true" />
      </button>
      <button type="button" aria-label="Cảm xúc và thao tác khác" title="Cảm xúc và thao tác khác" aria-expanded={open} onClick={toggle} className={ICON}>
        <FaceSmileIcon className="size-5" aria-hidden="true" />
      </button>
      {open && (
        <div style={{ left: place.left }} className={cn('absolute w-max overflow-hidden rounded-tile border border-line bg-surface shadow-menu', place.below ? 'top-full mt-1' : 'bottom-full mb-1')}>
          <div className="flex gap-1 border-b border-line p-2">
            {REACTIONS.map(({ name, icon, label }) => (
              <button
                key={name}
                type="button"
                aria-label={label}
                title={label}
                aria-pressed={myReaction === name}
                onClick={run(() => onReact(myReaction === name ? null : name))}
                className={cn('grid size-8 place-items-center rounded-pill text-xl hover:bg-hover', myReaction === name && 'bg-primary-soft')}
              >
                {icon}
              </button>
            ))}
          </div>
          <button type="button" className={ITEM} onClick={run(onReply)}>Trả lời</button>
          <button type="button" className={ITEM} onClick={run(onPin)}>{pinned ? 'Bỏ ghim' : 'Ghim'}</button>
          {onRecall && <button type="button" className={cn(ITEM, 'text-danger')} onClick={run(onRecall)}>Thu hồi</button>}
          {onRemove && <button type="button" className={cn(ITEM, 'text-danger')} onClick={run(onRemove)}>Gỡ tin (quản lý)</button>}
        </div>
      )}
    </div>
  );
}
