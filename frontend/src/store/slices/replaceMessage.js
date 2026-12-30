/** Thay một tin bằng bản mới cùng mã. Phiên không còn trên màn thì bỏ qua. */
export function replaceMessage(session, message) {
  if (!session) return;
  session.messages = session.messages.map((item) => (item.id === message.id ? message : item));
}
