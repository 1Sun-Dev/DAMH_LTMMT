/** Kiểm tra mật khẩu mới trước khi gửi (server kiểm tra lại). Trả về câu lỗi, hoặc '' nếu được. */
export function checkNewPassword(newPassword, again) {
  if (newPassword.length < 8) return 'Mật khẩu mới phải từ 8 ký tự';
  if (newPassword !== again) return 'Hai lần nhập mật khẩu mới không giống nhau';
  return '';
}
