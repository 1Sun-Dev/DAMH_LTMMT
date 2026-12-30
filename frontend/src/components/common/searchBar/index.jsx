import { ChevronDownIcon, ChevronUpIcon, XMarkIcon } from '@heroicons/react/24/outline';
import { useMemo, useState } from 'react';

import { Button } from '~/components/ui/button';
import { searchMessages } from '~/utils/messages';

/**
 * Tìm tin trong cuộc đang mở và các cuộc cũ đã tải về. Gõ là nhảy tới tin mới nhất khớp;
 * Enter hoặc mũi tên lên đi tới tin cũ hơn, mũi tên xuống về tin mới hơn.
 */
export default function SearchBar({ sessions, onJump, onClose }) {
  const [query, setQuery] = useState('');
  const [step, setStep] = useState(0); // 0 = tin mới nhất, 1 = tin cũ hơn kế đó...
  const found = useMemo(() => searchMessages(sessions, query), [sessions, query]);

  const show = (keys, nextStep) => {
    setStep(nextStep);
    if (keys.length) onJump(keys[keys.length - 1 - nextStep]);
  };
  const move = (change) => show(found, (step + change + found.length) % found.length);

  const change = (event) => {
    setQuery(event.target.value);
    show(searchMessages(sessions, event.target.value), 0);
  };

  const onKeyDown = (event) => {
    if (event.key === 'Escape') onClose();
    if (event.key === 'Enter' && found.length) move(1);
  };

  const count = found.length ? `${Math.min(step, found.length - 1) + 1}/${found.length}` : 'Không thấy';

  return (
    <div role="search" className="flex items-center gap-1 border-b border-line px-3 py-2 md:px-5">
      <input
        type="text"
        autoFocus
        value={query}
        onChange={change}
        onKeyDown={onKeyDown}
        aria-label="Tìm tin nhắn"
        placeholder="Tìm tin nhắn, gõ không dấu cũng được"
        className="h-control min-w-0 flex-1 rounded-pill border border-line-strong bg-surface px-4 placeholder:text-fg-muted"
      />
      <span role="status" className="shrink-0 px-2 text-label text-fg-muted">{query.trim() && count}</span>
      <Button variant="ghost" size="icon" aria-label="Tin cũ hơn" disabled={!found.length} onClick={() => move(1)}><ChevronUpIcon className="size-5" aria-hidden="true" /></Button>
      <Button variant="ghost" size="icon" aria-label="Tin mới hơn" disabled={!found.length} onClick={() => move(-1)}><ChevronDownIcon className="size-5" aria-hidden="true" /></Button>
      <Button variant="ghost" size="icon" aria-label="Đóng tìm kiếm" onClick={onClose}><XMarkIcon className="size-5" aria-hidden="true" /></Button>
    </div>
  );
}
