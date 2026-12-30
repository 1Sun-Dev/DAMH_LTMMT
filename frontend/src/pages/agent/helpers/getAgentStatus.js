/** Đang trực = online và không tạm nghỉ. Giống isOnDuty bên server. */
export const isOnDuty = (agent) => agent.online && !agent.paused;

/** Tự chọn thêm khách thì giữ được nhiều hơn mức máy tự giao, lúc đó viết "5/3" sẽ khó hiểu. */
export const formatLoad = (load, max) => (load > max ? `${load} khách` : `${load}/${max} khách`);

/** Đồng nghiệp có nhận thêm khách được không, kèm dòng mô tả. agent.max do quản lý chỉnh riêng từng người. */
export function getAgentStatus(agent) {
  if (agent.disabled) return { available: false, label: 'Đã khóa' };
  if (!agent.online) return { available: false, label: 'Offline' };
  if (agent.paused) return { available: false, label: `Đang tạm nghỉ, giữ ${formatLoad(agent.load, agent.max)}` };
  if (agent.load > agent.max) return { available: false, label: `Đang giữ ${agent.load} khách` };
  if (agent.load >= agent.max) return { available: false, label: `Đã đủ ${agent.max} khách` };
  return { available: true, label: `Đang giữ ${formatLoad(agent.load, agent.max)}` };
}
