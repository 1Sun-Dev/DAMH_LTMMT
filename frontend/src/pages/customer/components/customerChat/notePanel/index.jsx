import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import { getNoteError } from '~/pages/customer/helpers';
import { useChat } from '~/services/chatContext';

/** Không chờ được thì để lại cách liên hệ rồi rời hàng. Gửi xong server kết thúc phiên nên khung này tự mất. */
export default function NotePanel({ departmentName, departmentOnline }) {
  const chat = useChat();
  const [open, setOpen] = useState(false);
  const [contact, setContact] = useState('');
  const [text, setText] = useState('');
  const [error, setError] = useState('');

  const change = (setValue, event) => {
    setValue(event.target.value);
    setError('');
  };

  const submit = (event) => {
    event.preventDefault();
    const invalid = getNoteError({ contact, text });
    setError(invalid);
    if (!invalid) chat.leaveNote({ contact: contact.trim(), text: text.trim() });
  };

  if (!open) {
    return (
      <section className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-3">
        <p className="min-w-0 text-ui">{departmentOnline ? 'Không chờ được?' : `Phòng ${departmentName} chưa có ai trực lúc này.`}</p>
        <Button variant={departmentOnline ? 'outline' : 'default'} className="px-4" onClick={() => setOpen(true)}>Để lại lời nhắn</Button>
      </section>
    );
  }

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-3 overflow-y-auto border-b border-line px-5 py-4">
      <p className="text-ui text-fg-muted">Nhân viên sẽ liên hệ lại với bạn. Gửi xong bạn sẽ rời hàng đợi.</p>
      <FormField id="note-contact" label="Số điện thoại hoặc email" value={contact} onChange={(event) => change(setContact, event)} maxLength={100} autoFocus />
      <FormField id="note-text" label="Lời nhắn" as="textarea" rows={2} value={text} onChange={(event) => change(setText, event)} maxLength={1000} />
      <p role="alert" className="text-ui text-danger empty:hidden">{error}</p>
      <div className="flex justify-end gap-2">
        <Button variant="outline" onClick={() => setOpen(false)}>Chờ tiếp</Button>
        <Button type="submit">Gửi lời nhắn</Button>
      </div>
    </form>
  );
}
