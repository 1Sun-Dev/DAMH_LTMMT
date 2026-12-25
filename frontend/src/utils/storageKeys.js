// Khách giữ token ở localStorage (đóng tab vẫn vào lại được), nhân viên giữ ở sessionStorage (đóng tab là mất).
export const CUSTOMER_TOKEN = 'cs_token';
/** Có giá trị khi khách đang có cuộc chat chưa kết thúc, để trang giới thiệu mời vào lại. */
export const CUSTOMER_OPEN_CHAT = 'cs_open_chat';
export const CUSTOMER_OUTBOX = 'cs_outbox';
export const AGENT_TOKEN = 'ag_token';
export const AGENT_OUTBOX = 'ag_outbox';
/** Lỗi làm hỏng trang lần gần nhất, giữ lại để tìm nguyên nhân. */
export const LAST_CRASH = 'cs_last_crash';
