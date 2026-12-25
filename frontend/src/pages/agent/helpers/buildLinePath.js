/** Đường gấp khúc cho thẻ <path> của SVG. Số lớn nhất chạm mép trên, số 0 nằm ở đáy. */
export function buildLinePath(values, max, width, height) {
  const step = width / Math.max(1, values.length - 1);
  return values.map((value, index) => `${index ? 'L' : 'M'}${(index * step).toFixed(1)} ${(height - (value / max) * height).toFixed(1)}`).join('');
}
