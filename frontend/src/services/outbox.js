/** Mã riêng cho từng tin, để server bỏ qua bản gửi trùng. */
export const newCid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 10);

export function loadOutbox(storage, key) {
  try { return JSON.parse(storage.getItem(key)) || []; } catch { return []; }
}

/**
 * Gửi lại tin chưa được server xác nhận, mỗi đợt 10 tin cách nhau 2.5s để không vượt giới hạn tốc độ.
 * list() trả về các tin còn gửi được.
 */
export function makeResender(list, sendOne) {
  let timer = null;
  function later() { clearTimeout(timer); timer = setTimeout(flush, 2500); }
  function flush() {
    clearTimeout(timer);
    const items = list();
    if (!items.length) return;
    items.slice(0, 10).forEach(sendOne);
    later();
  }
  return { flush, later, stop: () => clearTimeout(timer) };
}
