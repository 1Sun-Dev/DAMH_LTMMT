import { ExclamationTriangleIcon } from '@heroicons/react/24/solid';

import { isLongWait } from '~/pages/agent/helpers';
import { formatWait } from '~/utils/formatWait';

/** Khách đã chờ bao lâu. Quá lâu thì chữ đỏ kèm dấu cảnh báo, để người không phân biệt được màu vẫn thấy. */
export default function WaitMark({ since, now }) {
  const text = formatWait(since, now);
  if (!isLongWait(since, now)) return <span className="shrink-0 text-tiny text-fg-muted">{text}</span>;
  return (
    <span className="flex shrink-0 items-center gap-1 text-tiny font-semibold text-danger">
      <ExclamationTriangleIcon className="size-4" aria-hidden="true" />
      {text}
    </span>
  );
}
