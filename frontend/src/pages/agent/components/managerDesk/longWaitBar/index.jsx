import { ExclamationTriangleIcon } from '@heroicons/react/24/solid';

import { countLongWaits, LONG_WAIT_MINUTES } from '~/pages/agent/helpers';
import { useNow } from '~/pages/agent/hooks';

/** Dải đỏ khi có khách chờ quá lâu. Hiện cả ở mục Báo cáo, Cài đặt..., để quản lý đang làm việc khác cũng biết. */
export default function LongWaitBar({ queue }) {
  const now = useNow(30000);
  const count = countLongWaits(queue, now);
  if (!count) return null;
  return (
    <p role="status" className="flex items-center justify-center gap-2 bg-danger px-4 py-2 text-ui font-semibold text-surface">
      <ExclamationTriangleIcon className="size-5 shrink-0" aria-hidden="true" />
      {count} khách đã chờ quá {LONG_WAIT_MINUTES} phút
    </p>
  );
}
