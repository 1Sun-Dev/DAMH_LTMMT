/** Lỗi đầu tiên của form để lại lời nhắn, hoặc chuỗi rỗng nếu gửi được. */
export function getNoteError({ contact, text }) {
  if (!contact.trim()) return 'Nhập số điện thoại hoặc email để nhân viên liên hệ lại.';
  if (!text.trim()) return 'Nhập lời nhắn.';
  return '';
}
