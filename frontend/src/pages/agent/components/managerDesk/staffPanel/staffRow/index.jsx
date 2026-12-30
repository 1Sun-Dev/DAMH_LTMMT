import Avatar from '~/components/common/avatar';
import { Button } from '~/components/ui/button';
import MaxStepper from '~/pages/agent/components/managerDesk/staffPanel/maxStepper';
import StaffEditor from '~/pages/agent/components/managerDesk/staffPanel/staffEditor';
import PersonText from '~/pages/agent/components/personText';
import { formatRating, getAgentStatus, getDepartmentName } from '~/pages/agent/helpers';
import { useChat } from '~/services/chatContext';
import { formatContact } from '~/utils/formatContact';

/** Một nhân viên. Bấm Sửa thì form mở ngay bên dưới dòng này. */
export default function StaffRow({ agent, departments, editing, onEdit, onLock }) {
  const chat = useChat();
  const place = `${getDepartmentName(departments, agent.department)}, ${getAgentStatus(agent).label.toLowerCase()}`;
  const detail = [place, formatContact(agent.phone, agent.email)].filter(Boolean).join(' · ');

  return (
    <li className="px-4 py-3">
      <div className="flex flex-wrap items-center gap-3">
        <Avatar name={agent.name} image={agent.avatar} online={agent.online} />
        <PersonText name={agent.name} detail={detail} />
        <span className="order-last w-full pl-14 text-ui text-fg-muted md:order-none md:w-auto md:pl-0">{formatRating(agent.ratingAvg, agent.ratingCount)}</span>
        <div className="flex w-full flex-wrap items-center gap-2 md:w-auto">
          <MaxStepper name={agent.name} max={agent.max} onChange={(max) => chat.setAgentMax(agent.username, max)} />
          <Button variant="outline" className="px-4" aria-expanded={editing} aria-label={`Sửa ${agent.name}`} onClick={onEdit}>Sửa</Button>
          <Button variant="outline" className="px-4" onClick={onLock} aria-label={`${agent.disabled ? 'Mở khóa' : 'Khóa'} ${agent.name}`}>{agent.disabled ? 'Mở khóa' : 'Khóa'}</Button>
        </div>
      </div>
      {editing && <StaffEditor agent={agent} departments={departments} />}
    </li>
  );
}
