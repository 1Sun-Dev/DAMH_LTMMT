import QueueList from '~/pages/agent/components/queueList';
import { cn } from '~/utils/cn';

/** Hàng đợi từng phòng. Phòng có khách chờ mà không ai trực thì báo màu cam. */
export default function QueueBoard({ rooms }) {
  return (
    <div className="mt-4 grid items-start gap-4 lg:grid-cols-2">
      {rooms.map((room) => {
        const unattended = room.waiting.length > 0 && !room.onDutyCount;
        return (
          <article key={room.id} className={cn('rounded-tile border', unattended ? 'border-warning' : 'border-line')}>
            <QueueList title={room.name} items={room.waiting} />
            <p className={cn('border-t px-4 py-3 text-ui', unattended ? 'border-warning text-warning' : 'border-line text-fg-muted')}>
              {unattended ? 'Khách đang chờ mà chưa có ai trực' : `${room.onDutyCount}/${room.staffCount} nhân viên đang trực`}
            </p>
          </article>
        );
      })}
    </div>
  );
}
