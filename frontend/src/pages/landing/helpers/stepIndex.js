/** Màn kế tiếp khi đi delta bước, không vượt màn đầu hay màn cuối. */
export function stepIndex(current, delta, count) {
  return Math.min(count - 1, Math.max(0, current + delta));
}
