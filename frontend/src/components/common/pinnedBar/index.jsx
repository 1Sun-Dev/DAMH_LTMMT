import { XMarkIcon } from '@heroicons/react/24/outline';
import { MapPinIcon } from '@heroicons/react/24/solid';

import { Button } from '~/components/ui/button';
import { describeMessage } from '~/utils/messages';

/** Tin đang ghim, nằm đầu khung chat. Bấm vào thì nhảy tới tin đó. Không có onUnpin là chỉ xem. */
export default function PinnedBar({ message, onJump, onUnpin }) {
  return (
    <div className="flex items-center gap-2 border-b border-line bg-surface px-3 md:px-5">
      <button type="button" onClick={onJump} className="flex min-w-0 flex-1 items-center gap-3 py-2 text-left">
        <MapPinIcon className="size-5 shrink-0 text-primary-deep" aria-hidden="true" />
        <span className="min-w-0">
          <span className="block text-label font-semibold">Tin đã ghim</span>
          <span className="block truncate text-label text-fg-muted">{message.name}: {describeMessage(message)}</span>
        </span>
      </button>
      {onUnpin && (
        <Button variant="ghost" size="icon" aria-label="Bỏ ghim" title="Bỏ ghim" onClick={onUnpin}>
          <XMarkIcon className="size-5" aria-hidden="true" />
        </Button>
      )}
    </div>
  );
}
