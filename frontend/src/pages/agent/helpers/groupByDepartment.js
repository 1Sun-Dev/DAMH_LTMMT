import { isOnDuty } from './getAgentStatus';

/** Gộp hàng đợi và nhân viên theo phòng, để quản lý nhìn từng phòng một. */
export function groupByDepartment(departments, queue, agents) {
  return departments.map(({ id, name }) => {
    const staff = agents.filter((agent) => agent.department === id && !agent.disabled);
    return {
      id,
      name,
      waiting: queue.filter((item) => item.department === id),
      staffCount: staff.length,
      onDutyCount: staff.filter(isOnDuty).length,
    };
  });
}

/** Tên phòng từ id; phòng vừa bị xoá khỏi danh sách thì hiện tạm id. */
export function getDepartmentName(departments, id) {
  return departments.find((department) => department.id === id)?.name ?? id;
}
