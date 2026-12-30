import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import ListSection from '~/pages/agent/components/listSection';
import { useChat } from '~/services/chatContext';
import { selectManager } from '~/store/slices/managerSlice';
import { formatDateTime } from '~/utils/formatDateTime';

/** Quản lý nào đã làm gì, mới trước cũ sau. Chỉ đọc: server không có lệnh sửa hay xoá nhật ký. */
export default function AuditList() {
  const { audit } = useSelector(selectManager);
  const chat = useChat();

  useEffect(() => {
    chat.loadAudit();
  }, [chat]);

  if (!audit) return <p className="px-4 py-6 text-fg-muted">Đang lấy nhật ký…</p>;

  return (
    <ListSection title="Thao tác của quản lý" count={`${audit.length} gần nhất`} emptyText={audit.length ? '' : 'Chưa có thao tác nào.'}>
      <ol className="divide-y divide-line">
        {audit.map((row, index) => (
          <li key={`${row.ts}-${index}`} className="flex flex-col gap-x-6 gap-y-1 px-4 py-3 text-ui md:flex-row">
            <span className="shrink-0 tabular-nums text-fg-muted md:w-28">{formatDateTime(row.ts)}</span>
            <span className="min-w-0 flex-1 [overflow-wrap:anywhere]">{row.text}</span>
            <span className="shrink-0 text-fg-muted">{row.name} ({row.username})</span>
          </li>
        ))}
      </ol>
    </ListSection>
  );
}
