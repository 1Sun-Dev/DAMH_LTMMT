import { hasMetAgent } from './getPhases';

function getActiveSubtitle(session, connected) {
  if (!connected) return 'Đang nối lại';
  return session.agentOnline ? 'Đang online' : 'Tạm mất kết nối, sẽ quay lại ngay';
}

function getEndedHeading(session) {
  if (session.endReason === 'idle') return { title: 'Phiên chat đã tự đóng', subtitle: 'Do lâu không có tin nhắn mới' };
  if (hasMetAgent(session)) return { title: 'Phiên chat đã kết thúc', subtitle: 'Cảm ơn bạn đã liên hệ' };
  if (session.endReason === 'abandoned') return { title: 'Bạn đã rời hàng đợi', subtitle: 'Do mất kết nối quá lâu' };
  if (session.endReason === 'note') return { title: 'Đã nhận lời nhắn của bạn', subtitle: 'Nhân viên sẽ liên hệ lại' };
  return { title: 'Bạn đã rời hàng đợi', subtitle: 'Phiên này chưa có nhân viên nào nhận' };
}

/** Tiêu đề và dòng phụ trên khung chat của khách, theo tình trạng phiên. */
export function getChatHeading(session, connected) {
  if (session.status === 'ended') return getEndedHeading(session);
  if (session.status === 'active') return { title: session.agentName || 'Nhân viên', subtitle: getActiveSubtitle(session, connected) };
  return { title: 'Đang chờ nhân viên', subtitle: 'Đã ghi nhận yêu cầu của bạn' };
}
