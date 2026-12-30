import { useState } from 'react';

import ListSection from '~/pages/agent/components/listSection';
import StaffForm from '~/pages/agent/components/managerDesk/staffForm';
import StaffRow from '~/pages/agent/components/managerDesk/staffPanel/staffRow';
import { isOnDuty } from '~/pages/agent/helpers';

/** Danh sách nhân viên kèm điểm sao, số khách tối đa, sửa, khóa/mở tài khoản, và form thêm người mới. */
export default function StaffPanel({ agents, departments, onCreate, onLock }) {
  const [editing, setEditing] = useState(null); // tên đăng nhập của người đang sửa
  const toggle = (username) => setEditing(username === editing ? null : username);

  return (
    <div className="grid items-start gap-6 lg:grid-cols-3">
      <div className="lg:col-span-2">
        <ListSection title="Danh sách" count={`${agents.filter(isOnDuty).length}/${agents.length} đang trực`}>
          <ul className="divide-y divide-line">
            {agents.map((agent) => (
              <StaffRow key={agent.username} agent={agent} departments={departments} editing={agent.username === editing} onEdit={() => toggle(agent.username)} onLock={() => onLock(agent)} />
            ))}
          </ul>
        </ListSection>
      </div>
      <StaffForm departments={departments.filter((room) => !room.hidden)} onCreate={onCreate} />
    </div>
  );
}
