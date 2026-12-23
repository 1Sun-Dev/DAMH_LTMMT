/** "4,5 sao, 12 lượt" */
export function formatRating(average, count) {
  if (!count) return 'Chưa có đánh giá';
  return `${String(average).replace('.', ',')} sao, ${count} lượt`;
}
