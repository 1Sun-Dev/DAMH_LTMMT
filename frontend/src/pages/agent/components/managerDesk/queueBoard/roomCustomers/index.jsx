import Avatar from '~/components/common/avatar';
import MultiRoomMark from '~/pages/agent/components/managerDesk/queueBoard/multiRoomMark';
import PersonText from '~/pages/agent/components/personText';
import { getDepartmentName } from '~/pages/agent/helpers';
import { useNow } from '~/pages/agent/hooks';
import { formatWait } from '~/utils/formatWait';

const ROW = 'flex items-center gap-3 px-4 py-2';

/** Khách của một phòng: người đang chờ đứng trước, theo số thứ tự; rồi tới người đang chat. */
export default function RoomCustomers({ waiting, active, departments }) {
  const now = useNow(30000);
  const renderMark = ({ rooms }) => rooms.length > 1 && <MultiRoomMark roomNames={rooms.map((id) => getDepartmentName(departments, id))} />;

  return (
    <ul>
      {waiting.map((chat, index) => (
        <li key={chat.sessionId} className={ROW}>
          <span className="grid size-control shrink-0 place-items-center rounded-input border border-line-strong font-semibold">{index + 1}</span>
          <PersonText name={chat.name} detail={chat.issue} />
          <span className="shrink-0 text-tiny text-fg-muted">{formatWait(chat.since, now)}</span>
          {renderMark(chat)}
        </li>
      ))}
      {active.map((chat) => (
        <li key={chat.sessionId} className={ROW}>
          <Avatar name={chat.name} />
          <PersonText name={chat.name} detail={chat.agentOnline ? `Đang chat với ${chat.agentName}` : `${chat.agentName} (mất kết nối)`} />
          {renderMark(chat)}
        </li>
      ))}
    </ul>
  );
}
