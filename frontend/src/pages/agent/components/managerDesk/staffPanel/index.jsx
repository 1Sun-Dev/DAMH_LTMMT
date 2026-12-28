import Avatar from '~/components/common/avatar';
import { Button } from '~/components/ui/button';
import ListSection from '~/pages/agent/components/listSection';
import StaffForm from '~/pages/agent/components/managerDesk/staffForm';
import PersonText from '~/pages/agent/components/personText';
import { formatContact } from '~/utils/formatContact';
import { formatRating, getAgentStatus, getDepartmentName, isOnDuty } from '~/pages/agent/helpers';

/** Danh sách nhân viên kèm điểm sao, khóa/mở tài khoản, và form thêm người mới. */
export default function StaffPanel({ agents, departments, max, onCreate, onLock }) {
  return (
    <div className="grid items-start gap-6 lg:grid-cols-3">
      <div className="lg:col-span-2">
        <ListSection title="Danh sách" count={`${agents.filter(isOnDuty).length}/${agents.length} đang trực`}>
          <ul className="divide-y divide-line">
            {agents.map((agent) => (
              <li key={agent.username} className="flex flex-wrap items-center gap-3 px-4 py-3">
                <Avatar name={agent.name} image={agent.avatar} online={agent.online} />
                <PersonText name={agent.name} detail={[`${getDepartmentName(departments, agent.department)}, ${getAgentStatus(agent, max).label.toLowerCase()}`, formatContact(agent.phone, agent.email)].filter(Boolean).join(' · ')} />
                <span className="order-last w-full pl-14 text-ui text-fg-muted md:order-none md:w-auto md:pl-0">{formatRating(agent.ratingAvg, agent.ratingCount)}</span>
                <Button variant="outline" className="px-4" onClick={() => onLock(agent)} aria-label={`${agent.disabled ? 'Mở khóa' : 'Khóa'} ${agent.name}`}>{agent.disabled ? 'Mở khóa' : 'Khóa'}</Button>
              </li>
            ))}
          </ul>
        </ListSection>
      </div>
      <StaffForm departments={departments} onCreate={onCreate} />
    </div>
  );
}
