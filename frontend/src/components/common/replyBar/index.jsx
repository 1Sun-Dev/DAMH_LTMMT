import { XMarkIcon } from '@heroicons/react/24/outline';

import { Button } from '~/components/ui/button';
import { describeMessage } from '~/utils/messages';

/** Dải "Đang trả lời ..." ngay trên ô nhập. */
export default function ReplyBar({ message, onCancel }) {
  return (
    <div className="flex items-center gap-2 border-t border-line px-3 pt-2 md:px-5">
      <div className="min-w-0 flex-1 border-l-2 border-primary-deep pl-3 text-label">
        <p className="truncate font-semibold">Trả lời {message.name}</p>
        <p className="truncate text-fg-muted">{describeMessage(message)}</p>
      </div>
      <Button variant="ghost" size="icon" aria-label="Thôi trả lời" onClick={onCancel}>
        <XMarkIcon className="size-5" aria-hidden="true" />
      </Button>
    </div>
  );
}
