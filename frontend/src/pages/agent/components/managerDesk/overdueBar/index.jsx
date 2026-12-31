import { ClockIcon } from '@heroicons/react/24/solid';

import { countOverdue } from '~/pages/agent/helpers';

/** Dải đỏ khi có cuộc chat để khách chờ trả lời quá lâu (server đã đánh dấu overdue). */
export default function OverdueBar({ activeChats }) {
  const count = countOverdue(activeChats);
  if (!count) return null;
  return (
    <p role="status" className="flex items-center justify-center gap-2 bg-danger px-4 py-2 text-ui font-semibold text-surface">
      <ClockIcon className="size-5 shrink-0" aria-hidden="true" />
      {count} cuộc chat khách đang chờ nhân viên trả lời quá lâu
    </p>
  );
}
