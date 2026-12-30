import { formatDuration } from './formatNetwork';

/** Chưa có số liệu thì ghi gạch, để không nhầm với "0 giây". */
export const formatAverage = (ms) => (ms === null ? '–' : formatDuration(ms));

/** "3 (12%)"; kỳ không có khách thì "0" */
export function formatShare(part, total) {
  if (!total) return '0';
  return `${part} (${Math.round((part / total) * 100)}%)`;
}

/** "4,5 (12)" */
export const formatStars = (average, count) => (count ? `${String(average).replace('.', ',')} (${count})` : '–');

/** Cuộc chat kết thúc ra sao, để đọc lướt trong danh sách tra cứu. */
export function getRecordOutcome({ agentName, endReason }) {
  if (endReason === 'note') return 'Để lại lời nhắn';
  if (!agentName) return 'Khách rời hàng đợi';
  return `${agentName} tiếp`;
}
