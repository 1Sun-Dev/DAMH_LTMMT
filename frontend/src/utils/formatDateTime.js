import { formatTime } from '~/utils/formatTime';

/** 14:05, 24/12 */
export function formatDateTime(ts) {
  const date = new Date(ts);
  return `${formatTime(ts)}, ${date.getDate()}/${date.getMonth() + 1}`;
}
