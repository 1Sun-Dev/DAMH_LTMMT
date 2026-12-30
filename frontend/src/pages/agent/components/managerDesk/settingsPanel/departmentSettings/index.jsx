import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import SettingCard from '~/pages/agent/components/managerDesk/settingsPanel/settingCard';
import { useChat } from '~/services/chatContext';

/** Thêm, đổi tên, ẩn phòng ban. Không có xoá, vì cuộc chat cũ còn thuộc về phòng đó. */
export default function DepartmentSettings({ departments }) {
  const chat = useChat();
  const [renaming, setRenaming] = useState(null); // mã phòng đang đổi tên

  const submit = (event) => {
    event.preventDefault();
    const name = new FormData(event.currentTarget).get('name').trim();
    if (renaming) chat.renameDepartment(renaming, name);
    else chat.createDepartment(name);
  };
  const current = departments.find((room) => room.id === renaming);

  return (
    <SettingCard title="Phòng ban" hint="Ẩn phòng thì khách mới không thấy nữa, cuộc chat đang mở vẫn tiếp tục.">
      <ul className="divide-y divide-line">
        {departments.map((room) => (
          <li key={room.id} className="flex items-center gap-2 py-2">
            <span className="min-w-0 flex-1 [overflow-wrap:anywhere]">{room.name}{room.hidden && <span className="text-fg-muted"> (đang ẩn)</span>}</span>
            <Button variant="outline" className="px-4" aria-label={`Đổi tên phòng ${room.name}`} onClick={() => setRenaming(room.id)}>Đổi tên</Button>
            <Button variant="outline" className="px-4" aria-label={`${room.hidden ? 'Hiện' : 'Ẩn'} phòng ${room.name}`} onClick={() => chat.hideDepartment(room.id, !room.hidden)}>{room.hidden ? 'Hiện' : 'Ẩn'}</Button>
          </li>
        ))}
      </ul>
      <form key={renaming} onSubmit={submit} className="mt-4 flex flex-col gap-3">
        <FormField id="department-name" name="name" label={current ? `Tên mới của phòng ${current.name}` : 'Thêm phòng'} defaultValue={current?.name} autoFocus={Boolean(current)} maxLength={40} autoComplete="off" required />
        <div className="flex gap-2">
          <Button type="submit">{current ? 'Lưu tên' : 'Thêm phòng'}</Button>
          {current && <Button variant="outline" onClick={() => setRenaming(null)}>Thôi</Button>}
        </div>
      </form>
    </SettingCard>
  );
}
