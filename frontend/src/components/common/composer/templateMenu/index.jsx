import { ChatBubbleBottomCenterTextIcon } from '@heroicons/react/24/outline';
import { useCallback, useState } from 'react';

import { Button } from '~/components/ui/button';
import { useDismiss } from '~/hooks/useDismiss';

/** Nút "Câu mẫu": bấm một câu là chữ vào ô nhập, nhân viên sửa lại rồi mới gửi. */
export default function TemplateMenu({ templates, onPick }) {
  const [open, setOpen] = useState(false);
  const close = useCallback(() => setOpen(false), []);
  const root = useDismiss(open, close);

  const pick = (text) => {
    close();
    onPick(text);
  };

  return (
    <div ref={root} className="relative shrink-0">
      <Button variant="ghost" size="icon" aria-label="Câu mẫu" title="Câu mẫu" aria-expanded={open} onClick={() => setOpen(!open)}>
        <ChatBubbleBottomCenterTextIcon className="size-5" aria-hidden="true" />
      </Button>
      {open && (
        <ul className="absolute bottom-full left-0 z-10 mb-2 max-h-menu w-screen max-w-menu overflow-y-auto rounded-tile border border-line bg-surface py-2 shadow-menu">
          {templates.map(({ id, title, text }) => (
            <li key={id}>
              <button type="button" onClick={() => pick(text)} className="block w-full px-4 py-2 text-left -outline-offset-2 hover:bg-hover">
                <span className="block text-ui font-semibold">{title}</span>
                <span className="line-clamp-2 text-label text-fg-muted">{text}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
