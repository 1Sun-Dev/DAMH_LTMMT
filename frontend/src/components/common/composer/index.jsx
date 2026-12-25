import { useLayoutEffect, useRef } from 'react';
import { PaperAirplaneIcon } from '@heroicons/react/24/solid';

import { Button } from '~/components/ui/button';

const MAX_HEIGHT = 140; // khớp max-h-composer
const BORDER = 2; // scrollHeight không tính viền trên dưới

/** Ô nhập tin. Chữ đang gõ do bên ngoài giữ, để nhân viên có bản nháp riêng cho từng khách. */
export default function Composer({ value, onChange, onSend, label, maxLength = 2000 }) {
  const input = useRef(null);

  useLayoutEffect(() => {
    const el = input.current;
    el.style.height = 'auto';
    el.style.height = `${Math.min(el.scrollHeight + BORDER, MAX_HEIGHT)}px`;
  }, [value]);

  const submit = (event) => {
    event.preventDefault();
    if (value.trim()) onSend(value);
    input.current.focus();
  };

  const onKeyDown = (event) => {
    // isComposing: đang bỏ dấu bằng bộ gõ tiếng Việt thì Enter chưa phải là gửi
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) submit(event);
  };

  return (
    <form onSubmit={submit} className="flex items-end gap-2 border-t border-line px-3 py-3 md:px-5">
      <textarea
        ref={input}
        rows={1}
        maxLength={maxLength}
        value={value}
        aria-label={label}
        placeholder={label}
        onChange={(event) => onChange(event.target.value)}
        onKeyDown={onKeyDown}
        className="block max-h-composer min-h-control min-w-0 flex-1 resize-none rounded-panel border border-line-strong bg-surface px-4 py-2 placeholder:text-fg-muted"
      />
      <Button type="submit" size="icon" aria-label="Gửi"><PaperAirplaneIcon className="size-5" aria-hidden="true" /></Button>
    </form>
  );
}
