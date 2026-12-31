import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import SettingCard from '~/pages/agent/components/managerDesk/settingsPanel/settingCard';
import { useChat } from '~/services/chatContext';

/** Câu hỏi thường gặp: khách đang chờ mà nhắn có từ khóa thì "Trợ lý tự động" trả lời. */
export default function FaqSettings({ faqs, onAsk }) {
  const chat = useChat();
  const [editing, setEditing] = useState(null); // câu đang sửa, null là đang thêm câu mới

  const submit = (event) => {
    event.preventDefault();
    const { keywords, answer } = Object.fromEntries(new FormData(event.currentTarget));
    chat.saveFaq({ id: editing?.id, keywords: keywords.trim(), answer: answer.trim() });
  };
  const askRemove = (faq) =>
    onAsk({ title: 'Xóa câu hỏi này?', body: `Bot sẽ không trả lời các câu có từ khóa “${faq.keywords}” nữa.`, action: 'Xóa', onOk: () => chat.removeFaq(faq.id) });

  return (
    <SettingCard title="Câu hỏi thường gặp (bot)" hint="Khách đang chờ mà nhắn có một trong các từ khóa (gõ không dấu vẫn khớp) thì bot trả lời ngay. Nhân viên đã nhận khách thì bot im.">
      <ul className="divide-y divide-line">
        {faqs.map((faq) => (
          <li key={faq.id} className="flex items-center gap-2 py-2">
            <div className="min-w-0 flex-1">
              <p className="truncate font-semibold">{faq.keywords}</p>
              <p className="truncate text-label text-fg-muted">{faq.answer}</p>
            </div>
            <Button variant="outline" className="px-4" aria-label={`Sửa câu hỏi ${faq.keywords}`} onClick={() => setEditing(faq)}>Sửa</Button>
            <Button variant="outline" className="px-4" aria-label={`Xóa câu hỏi ${faq.keywords}`} onClick={() => askRemove(faq)}>Xóa</Button>
          </li>
        ))}
      </ul>
      <form key={editing?.id} onSubmit={submit} className="mt-4 flex flex-col gap-3">
        <FormField id="faq-keywords" name="keywords" label="Từ khóa, cách nhau bằng dấu phẩy" placeholder="phí ship, phí vận chuyển" defaultValue={editing?.keywords} autoFocus={Boolean(editing)} maxLength={200} autoComplete="off" required />
        <FormField id="faq-answer" name="answer" label="Bot trả lời" as="textarea" rows={3} defaultValue={editing?.answer} maxLength={1000} required />
        <div className="flex gap-2">
          <Button type="submit">{editing ? 'Lưu câu hỏi' : 'Thêm câu hỏi'}</Button>
          {editing && <Button variant="outline" onClick={() => setEditing(null)}>Thôi</Button>}
        </div>
      </form>
    </SettingCard>
  );
}
