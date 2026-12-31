import Avatar from '~/components/common/avatar';
import ListSection from '~/pages/agent/components/listSection';
import PersonText from '~/pages/agent/components/personText';
import { getDepartmentName } from '~/pages/agent/helpers';
import { cn } from '~/utils/cn';

/** Mọi cuộc chat đang diễn ra: khách nào, đang ở với ai. Bấm vào thì mở xem. */
export default function ActiveChatList({ chats, departments, watchedId, onWatch }) {
  return (
    <ListSection title="Đang diễn ra" count={`${chats.length} cuộc chat`} emptyText={chats.length ? '' : 'Chưa có cuộc chat nào.'}>
      <ul>
        {chats.map((chat) => {
          const active = chat.sessionId === watchedId;
          const owner = chat.agentOnline ? chat.agentName : `${chat.agentName} (mất kết nối)`;
          const detail = chat.overdue ? `⏰ Chờ ${chat.agentName} trả lời quá lâu` : `${owner}, ${getDepartmentName(departments, chat.department)}`;
          return (
            <li key={chat.sessionId}>
              <button type="button" aria-current={active} onClick={() => onWatch(chat.sessionId)} className={cn('flex w-full items-center gap-3 px-4 py-3 -outline-offset-2', active ? 'bg-primary-soft' : 'hover:bg-hover')}>
                <Avatar name={chat.name} image={chat.customerAvatar} />
                <PersonText name={chat.name} detail={detail} strong={chat.overdue} />
              </button>
            </li>
          );
        })}
      </ul>
    </ListSection>
  );
}
