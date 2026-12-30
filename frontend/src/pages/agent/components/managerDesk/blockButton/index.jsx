import { NoSymbolIcon } from '@heroicons/react/24/outline';
import { useRef } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';

/** Nút chặn khách spam. Phải ghi lý do, vì lý do nằm trong nhật ký và danh sách chặn để sau này xét lại. */
export default function BlockButton({ username, name }) {
  const dialog = useRef(null);
  const chat = useChat();

  const submit = (event) => {
    event.preventDefault();
    const reason = new FormData(event.currentTarget).get('reason').trim();
    chat.blockCustomer(username, reason);
    dialog.current.close();
  };

  return (
    <>
      <Button variant="ghost" size="icon" aria-label={`Chặn khách ${name}`} title="Chặn khách" onClick={() => dialog.current.showModal()}>
        <NoSymbolIcon className="size-5" aria-hidden="true" />
      </Button>
      <dialog ref={dialog} aria-labelledby="block-title" className="m-auto w-full max-w-sm rounded-panel bg-surface p-6 text-fg shadow-menu backdrop:bg-canvas-dark/50">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <h2 id="block-title" className="text-card-title">Chặn khách {name}?</h2>
          <p className="text-ui text-fg-muted">Mọi cuộc chat của khách này kết thúc ngay và họ không đăng nhập lại được. Bạn bỏ chặn được ở mục Cài đặt.</p>
          <FormField id="block-reason" name="reason" label="Lý do" maxLength={200} pattern=".*\S.*" title="Nhập lý do chặn" autoComplete="off" required />
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => dialog.current.close()}>Thôi</Button>
            <Button type="submit" variant="destructive">Chặn khách</Button>
          </div>
        </form>
      </dialog>
    </>
  );
}
