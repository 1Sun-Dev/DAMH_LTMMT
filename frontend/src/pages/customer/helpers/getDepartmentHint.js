/** Dòng nhỏ dưới tên phòng: đang chat với ai, hoặc vào thì có phải chờ không. */
export function getDepartmentHint({ online, waiting }, session) {
  if (session?.status === 'active') return `Đang chat với ${session.agentName}`;
  if (session?.status === 'waiting') return 'Đang chờ nhân viên';
  if (!online) return 'Chưa có ai trực';
  return waiting ? `${waiting} người chờ` : 'Vào được ngay';
}
