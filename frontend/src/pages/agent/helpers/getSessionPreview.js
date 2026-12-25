/** Tin gần nhất của người (bỏ dòng hệ thống). */
export const getLastMessage = (session) => session.messages.findLast((message) => message.from !== 'system');

/** Dòng chữ nhỏ dưới tên khách trong danh sách. */
export function getSessionPreview(session) {
  if (session.closed) return 'Đã đóng';
  if (session.typing) return 'Đang gõ…';
  const last = getLastMessage(session);
  if (!last) return session.issue;
  return last.from === 'agent' ? `Bạn: ${last.text}` : last.text;
}
