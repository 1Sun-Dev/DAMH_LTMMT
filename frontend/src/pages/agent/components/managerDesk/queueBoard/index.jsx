import ListSection from '~/pages/agent/components/listSection';
import RoomCustomers from '~/pages/agent/components/managerDesk/queueBoard/roomCustomers';
import { cn } from '~/utils/cn';

/** Từng phòng: mọi khách đang chờ và đang chat. Phòng có khách chờ mà không ai trực thì báo màu cam. */
export default function QueueBoard({ rooms, departments }) {
  return (
    <div className="mt-4 grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
      {rooms.map((room) => {
        const unattended = room.waiting.length > 0 && !room.onDutyCount;
        const customerCount = room.waiting.length + room.active.length;
        return (
          <article key={room.id} className={cn('rounded-tile border', unattended ? 'border-warning' : 'border-line')}>
            <ListSection title={room.name} count={`${customerCount} khách`} emptyText={customerCount ? '' : 'Chưa có khách nào.'}>
              <RoomCustomers waiting={room.waiting} active={room.active} departments={departments} />
            </ListSection>
            <p className={cn('border-t px-4 py-3 text-ui', unattended ? 'border-warning text-warning' : 'border-line text-fg-muted')}>
              {unattended ? 'Khách đang chờ mà chưa có ai trực' : `${room.onDutyCount}/${room.staffCount} nhân viên đang trực`}
            </p>
          </article>
        );
      })}
    </div>
  );
}
