import { useState } from 'react';
import { useSelector } from 'react-redux';

import ListSection from '~/pages/agent/components/listSection';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';
import { selectManager } from '~/store/slices/managerSlice';
import { formatDateTime } from '~/utils/formatDateTime';

const FIELD = 'min-h-control w-full rounded-input border border-line-strong bg-surface px-4 py-2';

/** Ô chọn gửi cho ai: giá trị "all", "department:<mã>" hoặc "agent:<tên đăng nhập>". */
function TargetSelect({ value, onChange, departments, agents }) {
  return (
    <select aria-label="Gửi cho" value={value} onChange={(event) => onChange(event.target.value)} className={FIELD}>
      <option value="all">Tất cả nhân viên</option>
      <optgroup label="Một phòng ban">
        {departments.filter((item) => !item.hidden).map((item) => <option key={item.id} value={`department:${item.id}`}>Phòng {item.name}</option>)}
      </optgroup>
      <optgroup label="Một nhân viên">
        {agents.filter((item) => !item.disabled).map((item) => <option key={item.username} value={`agent:${item.username}`}>{item.name}</option>)}
      </optgroup>
    </select>
  );
}

function SentItem({ item }) {
  return (
    <li className="flex flex-col gap-1 px-4 py-3">
      <p className="text-tiny text-fg-muted">{formatDateTime(item.ts)} · gửi {item.targetLabel} · {item.fromName}</p>
      <p className="whitespace-pre-wrap [overflow-wrap:anywhere]">{item.text}</p>
      <p className="text-label font-semibold">Đã đọc {item.readNames.length}/{item.total}</p>
      {item.unreadNames.length > 0 && <p className="text-label text-fg-muted">Chưa đọc: {item.unreadNames.join(', ')}</p>}
    </li>
  );
}

/** Quản lý gửi thông báo cho tất cả, một phòng hoặc một nhân viên, và xem ai đã đọc. */
export default function AnnouncementPanel({ departments, agents }) {
  const chat = useChat();
  const { sentAnnouncements, saved } = useSelector(selectManager);
  const [target, setTarget] = useState('all');

  const submit = (event) => {
    event.preventDefault();
    const [kind, id] = target.split(':');
    chat.announce(kind, id ?? '', event.target.elements.text.value);
  };

  return (
    <div className="mt-6 grid items-start gap-6 lg:grid-cols-3">
      <form key={saved.announcement} onSubmit={submit} className="flex flex-col gap-3 rounded-panel border border-line bg-surface p-4">
        <h2 className="text-card-title">Gửi thông báo</h2>
        <TargetSelect value={target} onChange={setTarget} departments={departments} agents={agents} />
        <textarea name="text" aria-label="Nội dung thông báo" rows={4} maxLength={1000} required placeholder="Ví dụ: Chiều nay họp ca lúc 17h" className={FIELD} />
        <Button type="submit" className="self-end">Gửi</Button>
      </form>
      <div className="lg:col-span-2">
        <ListSection title="Đã gửi" count={`${sentAnnouncements.length} thông báo`} emptyText={sentAnnouncements.length ? '' : 'Chưa gửi thông báo nào.'}>
          <ul className="divide-y divide-line">
            {sentAnnouncements.map((item) => <SentItem key={item.id} item={item} />)}
          </ul>
        </ListSection>
      </div>
    </div>
  );
}
