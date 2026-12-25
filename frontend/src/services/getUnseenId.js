/**
 * Tin mới nhất của phía bên kia mà mình chưa báo "đã xem". 0 = không có gì để báo.
 * side = 'customer' | 'agent': phía của mình.
 */
export function getUnseenId(session, side) {
  const last = session.messages.findLast((message) => message.from !== side);
  const seen = (side === 'customer' ? session.seenByCustomer : session.seenByAgent) ?? 0;
  return last && last.id > seen ? last.id : 0;
}
