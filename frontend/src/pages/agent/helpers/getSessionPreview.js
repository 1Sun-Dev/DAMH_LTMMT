import { describeMessage } from '~/utils/messages';

/** Tin gần nhất của người (bỏ dòng hệ thống). */
export const getLastMessage = (session) => session.messages.findLast((message) => message.from !== 'system');

/** Dòng chữ nhỏ dưới tên khách trong danh sách. */
export function getSessionPreview(session) {
  if (session.closed) return 'Đã đóng';
  if (session.typing) return 'Đang gõ…';
  if (session.overdue) return '⏰ Khách đang chờ bạn trả lời';
  const last = getLastMessage(session);
  if (!last) return session.issue;
  const text = describeMessage(last);
  if (last.internal) return `Quản lý nhắn riêng: ${text}`;
  if (last.from === 'bot') return `Bot: ${text}`;
  return last.from === 'agent' ? `Bạn: ${text}` : text;
}
