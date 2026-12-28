import { useLayoutEffect, useRef } from 'react';
import { PaperClipIcon } from '@heroicons/react/24/outline';
import { PaperAirplaneIcon } from '@heroicons/react/24/solid';

import { Button } from '~/components/ui/button';
import { ACCEPT_MEDIA } from '~/utils/mediaRules';

const MAX_HEIGHT = 140; // khớp max-h-composer
const BORDER = 2; // scrollHeight không tính viền trên dưới

/**
 * Ô nhập tin. Chữ đang gõ do bên ngoài giữ, để nhân viên có bản nháp riêng cho từng khách.
 * onAttach(file): có thì hiện nút kẹp giấy để gửi ảnh/video.
 */
export default function Composer({ value, onChange, onSend, onAttach, label, maxLength = 2000 }) {
  const input = useRef(null);
  const filePicker = useRef(null);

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

  const pickFile = (event) => {
    const file = event.target.files[0];
    event.target.value = ''; // chọn lại đúng file vừa chọn vẫn gửi được lần nữa
    if (file) onAttach(file);
  };

  return (
    <form onSubmit={submit} className="flex items-end gap-2 border-t border-line px-3 py-3 md:px-5">
      {onAttach && (
        <>
          <input ref={filePicker} type="file" accept={ACCEPT_MEDIA} className="hidden" onChange={pickFile} />
          <Button variant="ghost" size="icon" aria-label="Gửi ảnh hoặc video" title="Gửi ảnh (≤5 MB) hoặc video (≤25 MB)" onClick={() => filePicker.current.click()}>
            <PaperClipIcon className="size-5" aria-hidden="true" />
          </Button>
        </>
      )}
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
