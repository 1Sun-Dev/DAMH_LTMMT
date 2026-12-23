/** Người Việt gọi nhau bằng tên, nên lấy chữ đầu của từ cuối. */
export function getInitial(name = '') {
  return name.trim().split(/\s+/).pop().charAt(0).toUpperCase() || '?';
}
