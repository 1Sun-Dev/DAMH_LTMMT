import { MegaphoneIcon } from '@heroicons/react/24/outline';

import { Button } from '~/components/ui/button';
import { formatDateTime } from '~/utils/formatDateTime';

/** Thông báo của quản lý mà nhân viên chưa đọc, nằm trên đầu cột danh sách. Bấm "Đã đọc" thì quản lý biết. */
export default function AnnouncementBar({ announcements, onRead }) {
  const unread = announcements.filter((item) => !item.read);
  if (!unread.length) return null;
  return (
    <section aria-label="Thông báo của quản lý" className="flex max-h-menu flex-col gap-2 overflow-y-auto border-b border-warning bg-warning-soft p-3">
      {unread.map((item) => (
        <article key={item.id} className="flex flex-col gap-1">
          <p className="flex items-center gap-2 text-tiny font-semibold text-warning">
            <MegaphoneIcon className="size-4 shrink-0" aria-hidden="true" />
            {item.fromName} · {formatDateTime(item.ts)}
          </p>
          <p className="whitespace-pre-wrap text-ui [overflow-wrap:anywhere]">{item.text}</p>
          <Button variant="outline" className="h-8 self-end px-3" onClick={() => onRead(item.id)}>Đã đọc</Button>
        </article>
      ))}
    </section>
  );
}
