import Avatar from '~/components/common/avatar';
import ListSection from '~/pages/agent/components/listSection';
import PersonText from '~/pages/agent/components/personText';
import { getAgentStatus, getDepartmentName } from '~/pages/agent/helpers';

/** Đồng nghiệp: phòng nào, ai online, đang giữ mấy khách. */
export default function AgentList({ agents, me, max, departments }) {
  return (
    <ListSection title="Đồng nghiệp" count={`${agents.filter((agent) => agent.online).length} online`}>
      <ul>
        {agents.map((agent) => (
          <li key={agent.username} className="flex items-center gap-3 px-4 py-3">
            <Avatar name={agent.name} image={agent.avatar} online={agent.online} />
            <PersonText
              name={agent.username === me.username ? `${agent.name} (bạn)` : agent.name}
              detail={`${getDepartmentName(departments, agent.department)}, ${getAgentStatus(agent, max).label.toLowerCase()}`}
            />
          </li>
        ))}
      </ul>
    </ListSection>
  );
}
