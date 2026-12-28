import { PlayIcon } from '@heroicons/react/24/solid';
import { useState } from 'react';

import { useMediaUrl } from '~/components/common/messageList/attachment/useMediaUrl';
import { formatBytes } from '~/utils/mediaRules';

function Placeholder({ children }) {
  return <span className="block rounded-input bg-canvas px-4 py-6 text-center text-label text-fg-muted">{children}</span>;
}

/** Ảnh tự tải ngay; bấm vào thì mở ảnh lớn ở thẻ mới. */
function ImageAttachment({ viewer, attachment }) {
  const { url, failed } = useMediaUrl(viewer, attachment.id, true);
  if (failed) return <Placeholder>Không tải được ảnh</Placeholder>;
  if (!url) return <Placeholder>Đang tải ảnh…</Placeholder>;
  return (
    <a href={url} target="_blank" rel="noreferrer" aria-label="Mở ảnh cỡ lớn">
      <img src={url} alt="Ảnh trong cuộc chat" className="block max-h-media max-w-full rounded-input object-contain" />
    </a>
  );
}

/** Video nặng nên chỉ tải khi người xem bấm, để mở lại cuộc chat cũ không phải tải hàng chục MB. */
function VideoAttachment({ viewer, attachment }) {
  const [wanted, setWanted] = useState(false);
  const { url, failed } = useMediaUrl(viewer, attachment.id, wanted);
  if (failed) return <Placeholder>Không tải được video</Placeholder>;
  if (!wanted) {
    return (
      <button type="button" onClick={() => setWanted(true)} className="flex items-center gap-2 rounded-input bg-canvas px-4 py-3 text-label font-semibold text-heading hover:bg-hover">
        <PlayIcon className="size-5" aria-hidden="true" />
        Xem video ({formatBytes(attachment.size)})
      </button>
    );
  }
  if (!url) return <Placeholder>Đang tải video…</Placeholder>;
  return <video src={url} controls autoPlay className="block max-h-media max-w-full rounded-input" />;
}

/** Ảnh hoặc video đính kèm trong một bong bóng chat. viewer = 'customer' | 'agent': ai đang xem, để lấy đúng token. */
export default function Attachment({ viewer, attachment }) {
  if (attachment.kind === 'video') return <VideoAttachment viewer={viewer} attachment={attachment} />;
  return <ImageAttachment viewer={viewer} attachment={attachment} />;
}
