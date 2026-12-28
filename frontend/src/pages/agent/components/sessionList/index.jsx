import Avatar from '~/components/common/avatar';
import CountBadge from '~/components/common/countBadge';
import ListSection from '~/pages/agent/components/listSection';
import PersonText from '~/pages/agent/components/personText';
import { formatLoad, getLastMessage, getSessionPreview } from '~/pages/agent/helpers';
import { cn } from '~/utils/cn';
import { formatTime } from '~/utils/formatTime';

/** Khách nhân viên đang phụ trách, kèm tin mới nhất và số tin chưa đọc. */
export default function SessionList({ sessions, current, max, onSelect }) {
  const openCount = sessions.filter((session) => !session.closed).length;
  return (
    <ListSection title="Đang chat" count={formatLoad(openCount, max)} emptyText={sessions.length ? '' : 'Chưa có khách nào.'}>
      <ul>
        {sessions.map((session) => {
          const last = getLastMessage(session);
          return (
            <li key={session.id}>
              <button type="button" aria-current={session.id === current} onClick={() => onSelect(session.id)} className={cn('flex w-full items-center gap-3 px-4 py-3 -outline-offset-2', session.id === current ? 'bg-primary-soft' : 'hover:bg-hover')}>
                <Avatar name={session.customerName} image={session.customerAvatar} online={!session.closed && session.customerOnline} />
                <PersonText name={session.customerName} detail={getSessionPreview(session)} strong={session.unread > 0} />
                <span className="flex shrink-0 flex-col items-end gap-1 text-tiny text-fg-muted">
                  {last && formatTime(last.ts)}
                  <CountBadge count={session.unread} />
                </span>
              </button>
            </li>
          );
        })}
      </ul>
    </ListSection>
  );
}
