import { attachmentLabel } from '~/utils/mediaRules';

export const RECALLED = 'Tin nhắn đã được thu hồi';

/** Một dòng chữ thay cho cả tin: dùng ở danh sách khách, phần trích, thanh ghim. */
export function describeMessage(message) {
  if (message.recalled) return RECALLED;
  if (message.attachment) return attachmentLabel(message.attachment.kind); // tin chỉ có file thì không có chữ
  return message.text;
}

/** Mã tin đánh lại từ 1 ở mỗi cuộc chat, nên phải ghép thêm mã cuộc mới không trùng trên màn. */
export const messageKey = (sessionId, messageId) => `${sessionId}-${messageId}`;

/**
 * Có hiện nút Thu hồi không. Server vẫn kiểm tra lại (Backend/services/MessageService.java).
 * Câu mở đầu không có cid. Tin trước agentSince là của nhân viên phụ trách trước.
 */
export function canRecall(message, mine, agentSince = 0) {
  return message.from === mine && Boolean(message.cid) && message.id > agentSince;
}

/** "Đổi gói CƯỚC" -> "doi goi cuoc", để gõ không dấu vẫn tìm ra. */
export const toSearchText = (text) => text.normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase();

/** Mã các tin có chứa từ khóa, cũ trước mới sau. sessions = [{id, messages}], gồm cả các cuộc cũ. */
export function searchMessages(sessions, query) {
  const wanted = toSearchText(query.trim());
  if (!wanted) return [];
  return sessions.flatMap(({ id, messages }) =>
    messages
      .filter((message) => message.from !== 'system' && !message.recalled && toSearchText(message.text).includes(wanted))
      .map((message) => messageKey(id, message.id)),
  );
}
