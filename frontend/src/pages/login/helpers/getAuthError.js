/** Lỗi đầu tiên của form đăng nhập, đăng ký; chuỗi rỗng nếu gửi được. Server vẫn kiểm tra lại y như vậy. */
export function getAuthError({ name, username, password }, registering) {
  if (!username.trim() || !password) return 'Nhập tên đăng nhập và mật khẩu.';
  if (!registering) return '';
  if (!name.trim()) return 'Nhập họ tên để nhân viên biết cách xưng hô.';
  if (!/^[a-z0-9_.]{3,30}$/i.test(username.trim())) return 'Tên đăng nhập gồm 3 đến 30 ký tự: chữ không dấu, số, dấu chấm hoặc gạch dưới.';
  if (password.length < 8) return 'Mật khẩu cần ít nhất 8 ký tự.';
  return '';
}
