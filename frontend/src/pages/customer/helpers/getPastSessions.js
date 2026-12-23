/**
 * Cuộc cũ của đúng phòng đang xem. Bấm đổi phòng nhanh thì câu trả lời của phòng trước có thể về muộn, phải bỏ qua.
 * Cuộc đang mở trên màn (kể cả vừa kết thúc) đã được vẽ riêng nên không lặp lại.
 */
export function getPastSessions(history, department, currentId) {
  if (history.department !== department) return [];
  return history.sessions.filter((session) => session.id !== currentId);
}
