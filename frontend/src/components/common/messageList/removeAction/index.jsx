import { TrashIcon } from '@heroicons/react/24/outline';

import { cn } from '~/utils/cn';

/** Nút gỡ tin cho quản lý đang xem mà chưa tiếp quản: chỉ có việc này, không thả cảm xúc hay trả lời thay. */
export default function RemoveAction({ own, onRemove }) {
  return (
    <div className={cn('absolute top-1/2 -translate-y-1/2 opacity-0 focus-within:opacity-100 group-hover:opacity-100 [@media(hover:none)]:opacity-100', own ? 'right-full mr-1' : 'left-full ml-1')}>
      <button type="button" aria-label="Gỡ tin này (quản lý)" title="Gỡ tin vi phạm" onClick={onRemove} className="grid size-8 place-items-center rounded-pill text-fg-muted hover:bg-hover hover:text-danger">
        <TrashIcon className="size-4" aria-hidden="true" />
      </button>
    </div>
  );
}
