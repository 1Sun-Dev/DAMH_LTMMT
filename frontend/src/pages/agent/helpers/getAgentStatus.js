/** Đang trực = online và không tạm nghỉ. Giống isOnDuty bên server. */
export const isOnDuty = (agent) => agent.online && !agent.paused;

/** Đồng nghiệp có nhận thêm khách được không, kèm dòng mô tả. */
export function getAgentStatus(agent, maxSessions) {
  if (agent.disabled) return { available: false, label: 'Đã khóa' };
  if (!agent.online) return { available: false, label: 'Offline' };
  if (agent.paused) return { available: false, label: `Đang tạm nghỉ, giữ ${agent.load}/${maxSessions} khách` };
  if (agent.load >= maxSessions) return { available: false, label: `Đã đủ ${maxSessions} khách` };
  return { available: true, label: `Đang giữ ${agent.load}/${maxSessions} khách` };
}
