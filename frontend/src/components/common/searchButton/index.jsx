import { MagnifyingGlassIcon } from '@heroicons/react/24/outline';

import { Button } from '~/components/ui/button';

/** Nút kính lúp ở đầu khung chat, bật tắt thanh tìm tin. */
export default function SearchButton({ searching, onToggle }) {
  return (
    <Button variant="ghost" size="icon" aria-label="Tìm tin nhắn" title="Tìm tin nhắn" aria-pressed={searching} onClick={onToggle}>
      <MagnifyingGlassIcon className="size-5" aria-hidden="true" />
    </Button>
  );
}
