/**
 * Dòng phụ dưới tên khách ở khung quản lý đang xem.
 * row = cuộc chat trong danh sách đang diễn ra (không có = đã kết thúc hoặc về hàng đợi); mine = quản lý đã tiếp quản.
 */
export function getWatchSubtitle(row, mine) {
  if (!row) return 'Không còn nhân viên phụ trách';
  if (mine) return 'Bạn đang phụ trách cuộc chat này';
  return `Đang chat với ${row.agentName}`;
}
