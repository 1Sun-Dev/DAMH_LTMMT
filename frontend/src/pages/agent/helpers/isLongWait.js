/** Khách đứng chờ quá mức này thì báo đỏ. */
export const LONG_WAIT_MINUTES = 5;

export function isLongWait(since, now) {
  return now - since >= LONG_WAIT_MINUTES * 60000;
}

/** Bao nhiêu khách trong hàng đang chờ quá lâu. */
export const countLongWaits = (queue, now) => queue.filter((item) => isLongWait(item.since, now)).length;

/** Số cuộc chat đang để khách chờ trả lời quá lâu (server đã báo quản lý, dòng có overdue = true). */
export const countOverdue = (activeChats) => activeChats.filter((chat) => chat.overdue).length;
