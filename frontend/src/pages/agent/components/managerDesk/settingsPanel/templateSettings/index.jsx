import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import SettingCard from '~/pages/agent/components/managerDesk/settingsPanel/settingCard';
import { useChat } from '~/services/chatContext';

/** Câu trả lời mẫu cho nhân viên. */
export default function TemplateSettings({ templates, onAsk }) {
  const chat = useChat();
  const [editing, setEditing] = useState(null); // câu đang sửa, null là đang thêm câu mới

  const submit = (event) => {
    event.preventDefault();
    const { title, text } = Object.fromEntries(new FormData(event.currentTarget));
    chat.saveTemplate({ id: editing?.id, title: title.trim(), text: text.trim() });
  };
  const askRemove = (template) =>
    onAsk({ title: `Xóa câu mẫu “${template.title}”?`, body: 'Nhân viên sẽ không còn thấy câu này.', action: 'Xóa', onOk: () => chat.removeTemplate(template.id) });

  return (
    <SettingCard title="Câu trả lời mẫu" hint="Nhân viên bấm nút Câu mẫu cạnh ô nhập để chèn, sửa lại được trước khi gửi.">
      <ul className="divide-y divide-line">
        {templates.map((template) => (
          <li key={template.id} className="flex items-center gap-2 py-2">
            <div className="min-w-0 flex-1">
              <p className="truncate font-semibold">{template.title}</p>
              <p className="truncate text-label text-fg-muted">{template.text}</p>
            </div>
            <Button variant="outline" className="px-4" aria-label={`Sửa câu mẫu ${template.title}`} onClick={() => setEditing(template)}>Sửa</Button>
            <Button variant="outline" className="px-4" aria-label={`Xóa câu mẫu ${template.title}`} onClick={() => askRemove(template)}>Xóa</Button>
          </li>
        ))}
      </ul>
      <form key={editing?.id} onSubmit={submit} className="mt-4 flex flex-col gap-3">
        <FormField id="template-title" name="title" label={editing ? 'Sửa tên câu mẫu' : 'Tên câu mẫu mới'} defaultValue={editing?.title} autoFocus={Boolean(editing)} maxLength={40} autoComplete="off" required />
        <FormField id="template-text" name="text" label="Nội dung" as="textarea" rows={3} defaultValue={editing?.text} maxLength={500} required />
        <div className="flex gap-2">
          <Button type="submit">{editing ? 'Lưu câu mẫu' : 'Thêm câu mẫu'}</Button>
          {editing && <Button variant="outline" onClick={() => setEditing(null)}>Thôi</Button>}
        </div>
      </form>
    </SettingCard>
  );
}
