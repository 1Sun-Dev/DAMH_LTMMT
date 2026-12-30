import { PaperClipIcon } from '@heroicons/react/24/outline';
import { PaperAirplaneIcon } from '@heroicons/react/24/solid';
import { useEffect, useLayoutEffect, useRef, useState } from 'react';

import CaptureButton from '~/components/common/composer/captureButton';
import ImagePreview from '~/components/common/composer/imagePreview';
import TemplateMenu from '~/components/common/composer/templateMenu';
import { Button } from '~/components/ui/button';
import { insertText } from '~/utils/insertText';
import { ACCEPT_MEDIA } from '~/utils/mediaRules';

const MAX_HEIGHT = 140; // khớp max-h-composer
const BORDER = 2; // scrollHeight không tính viền trên dưới

/**
 * Ô nhập tin. Chữ đang gõ do bên ngoài giữ, để nhân viên có bản nháp riêng cho từng khách.
 * onAttach(file): có thì gửi được ảnh/video bằng nút kẹp giấy, chụp màn hình, hoặc dán (Ctrl+V).
 * templates: câu trả lời mẫu, chỉ màn nhân viên có.
 * focusKey: đổi sang giá trị khác thì đưa con trỏ vào ô, vd. vừa bấm Trả lời một tin.
 */
export default function Composer({ value, onChange, onSend, onAttach, label, templates = [], focusKey, maxLength = 2000 }) {
  const input = useRef(null);
  const filePicker = useRef(null);
  const [preview, setPreview] = useState(null); // ảnh vừa dán hoặc vừa chụp, chờ xem lại

  useEffect(() => {
    if (focusKey) input.current.focus();
  }, [focusKey]);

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

  const pickTemplate = (text) => {
    onChange(insertText(value, text));
    input.current.focus();
  };

  const pickFile = (event) => {
    const file = event.target.files[0];
    event.target.value = ''; // chọn lại đúng file vừa chọn vẫn gửi được lần nữa
    if (file) onAttach(file);
  };

  const paste = (event) => {
    const image = [...event.clipboardData.files].find((file) => file.type.startsWith('image/'));
    if (!image || !onAttach) return; // dán chữ thì để trình duyệt tự làm
    event.preventDefault();
    setPreview(image);
  };

  const sendPreview = () => {
    onAttach(preview);
    setPreview(null);
  };

  return (
    <form onSubmit={submit} className="flex items-end gap-2 border-t border-line px-3 py-3 md:px-5">
      {onAttach && (
        <>
          <input ref={filePicker} type="file" accept={ACCEPT_MEDIA} className="hidden" onChange={pickFile} />
          <Button variant="ghost" size="icon" aria-label="Gửi ảnh hoặc video" title="Gửi ảnh (≤5 MB) hoặc video (≤25 MB)" onClick={() => filePicker.current.click()}>
            <PaperClipIcon className="size-5" aria-hidden="true" />
          </Button>
          <CaptureButton onCapture={setPreview} />
          <ImagePreview file={preview} onSend={sendPreview} onClose={() => setPreview(null)} />
        </>
      )}
      {templates.length > 0 && <TemplateMenu templates={templates} onPick={pickTemplate} />}
      <textarea
        ref={input}
        rows={1}
        maxLength={maxLength}
        value={value}
        aria-label={label}
        placeholder={label}
        onChange={(event) => onChange(event.target.value)}
        onKeyDown={onKeyDown}
        onPaste={paste}
        className="block max-h-composer min-h-control min-w-0 flex-1 resize-none rounded-panel border border-line-strong bg-surface px-4 py-2 placeholder:text-fg-muted"
      />
      <Button type="submit" size="icon" aria-label="Gửi"><PaperAirplaneIcon className="size-5" aria-hidden="true" /></Button>
    </form>
  );
}
