import { addCustomerRooms } from './addCustomerRooms';
import { isOnDuty } from './getAgentStatus';

/**
 * Gộp khách và nhân viên theo phòng, để quản lý nhìn từng phòng một. activeChats chỉ quản lý mới có.
 * Mỗi phòng một khách chỉ có một cuộc đang mở, nên số cuộc trong phòng cũng là số khách.
 */
export function groupByDepartment(departments, queue, agents, activeChats = []) {
  const chats = addCustomerRooms([...queue, ...activeChats]);
  return departments.map(({ id, name }) => {
    const staff = agents.filter((agent) => agent.department === id && !agent.disabled);
    const inRoom = chats.filter((chat) => chat.department === id);
    return {
      id,
      name,
      waiting: inRoom.filter((chat) => !chat.agent), // chưa có ai nhận
      active: inRoom.filter((chat) => chat.agent),
      staffCount: staff.length,
      onDutyCount: staff.filter(isOnDuty).length,
    };
  });
}

/** Tên phòng từ id; phòng vừa bị xoá khỏi danh sách thì hiện tạm id. */
export function getDepartmentName(departments, id) {
  return departments.find((department) => department.id === id)?.name ?? id;
}
