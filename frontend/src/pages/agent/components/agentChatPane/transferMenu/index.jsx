import { useCallback, useState } from 'react';

import Avatar from '~/components/common/avatar';
import { Button } from '~/components/ui/button';
import PersonText from '~/pages/agent/components/personText';
import { getAgentStatus, getDepartmentName } from '~/pages/agent/helpers';
import { useDismiss } from '~/pages/agent/hooks';
import { cn } from '~/utils/cn';

const ITEM = 'flex w-full items-center gap-3 px-4 py-2 -outline-offset-2 enabled:hover:bg-hover disabled:opacity-60';

/**
 * Nút "Chuyển": giao khách cho một đồng nghiệp còn chỗ, hoặc sang hàng của phòng khác đang có người trực.
 * Quản lý dùng lại với label khác và không truyền rooms.
 */
export default function TransferMenu({ label = 'Chuyển', colleagues, rooms = [], departments, max, onAgent, onDepartment }) {
  const [open, setOpen] = useState(false);
  const close = useCallback(() => setOpen(false), []);
  const root = useDismiss(open, close);

  const choose = (action, value) => {
    close();
    action(value);
  };

  return (
    <div ref={root} className="shrink-0 md:relative">
      <Button variant="outline" className="px-4" aria-expanded={open} onClick={() => setOpen(!open)}>{label}</Button>
      {open && (
        <div className="absolute right-3 top-full z-10 mt-2 max-h-menu w-screen max-w-menu overflow-y-auto rounded-tile border border-line bg-surface py-2 shadow-menu md:right-0">
          {rooms.length > 0 && <p className="px-4 py-1 text-label font-semibold">Sang phòng khác</p>}
          {rooms.map((room) => (
            <button key={room.id} type="button" disabled={!room.onDutyCount} onClick={() => choose(onDepartment, room.id)} className={ITEM}>
              <PersonText name={room.name} detail={room.onDutyCount ? `${room.onDutyCount} người đang trực, ${room.waiting.length} khách chờ` : 'Chưa có ai trực'} />
            </button>
          ))}
          <p className={cn('px-4 pb-1 text-label font-semibold', rooms.length > 0 && 'mt-2 border-t border-line pt-3')}>Cho nhân viên</p>
          {!colleagues.length && <p className="px-4 py-1 text-label text-fg-muted">Chưa có nhân viên nào khác.</p>}
          {colleagues.map((agent) => {
            const { available, label: status } = getAgentStatus(agent, max);
            return (
              <button key={agent.username} type="button" disabled={!available} onClick={() => choose(onAgent, agent.username)} className={ITEM}>
                <Avatar name={agent.name} image={agent.avatar} online={agent.online} />
                <PersonText name={agent.name} detail={`${getDepartmentName(departments, agent.department)}, ${status.toLowerCase()}`} />
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}
