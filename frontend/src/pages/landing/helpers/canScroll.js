/** Màn thấp hơn nội dung (điện thoại nằm ngang) thì phải cuộn hết màn đó rồi mới sang màn khác. */
export function canScroll(element, direction) {
  if (!element) return false;
  const room = element.scrollHeight - element.clientHeight;
  if (direction > 0) return element.scrollTop < room - 1;
  return element.scrollTop > 1;
}
