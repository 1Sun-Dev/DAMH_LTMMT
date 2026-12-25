/**
 * Dòng "Đã gửi" / "Đã xem" dưới tin cuối cùng của mình, giống Zalo.
 * seenUpTo = phía bên kia đã đọc tới tin số mấy; không truyền thì không hiện (màn quản lý xem hộ).
 */
export function getReceipt(messages, mine, seenUpTo) {
  if (seenUpTo === undefined) return null;
  const last = messages.findLast((message) => message.from === mine);
  if (!last) return null;
  return { id: last.id, label: last.id <= seenUpTo ? 'Đã xem' : 'Đã gửi' };
}
