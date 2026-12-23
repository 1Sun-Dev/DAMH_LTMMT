/** Dòng nhỏ dưới tên phòng: đang chat với ai, hoặc vào thì có phải chờ không. */
export function getDepartmentHint({ online, waiting }, session) {
  if (session?.status === 'active') return `Đang chat với ${session.agentName}`;
  if (session?.status === 'waiting') return `Bạn đứng thứ ${session.position || '…'}`;
  if (!online) return 'Chưa có ai trực';
  return waiting ? `${waiting} người chờ` : 'Vào được ngay';
}
