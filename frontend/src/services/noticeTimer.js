/** Hiện thông báo ngắn rồi tự ẩn sau 4 giây. show(text) đổi chữ đang hiện. */
export function makeNotifier(show) {
  let timer = null;
  return (text) => {
    clearTimeout(timer);
    show(text);
    timer = setTimeout(() => show(''), 4000);
  };
}
