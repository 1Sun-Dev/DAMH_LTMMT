import { useMediaUrl } from '~/hooks/useMediaUrl';
import { useChat } from '~/services/chatContext';
import { cn } from '~/utils/cn';
import { getInitial } from '~/utils/getInitial';

/**
 * Ảnh đại diện. image = mã file ảnh (từ profile); chưa có ảnh, đang tải hoặc không được xem thì hiện chữ cái đầu.
 * Có truyền online thì hiện thêm chấm trạng thái.
 */
export default function Avatar({ name, image, online, className }) {
  const chat = useChat();
  // Trang giới thiệu không có kết nối chat, cũng không có ảnh thật
  const { url } = useMediaUrl(chat?.viewer, image, Boolean(image && chat));

  return (
    <span className={cn('relative grid size-control shrink-0 place-items-center rounded-pill bg-track font-semibold text-heading', className)} aria-hidden="true">
      {url ? <img src={url} alt="" className="size-full rounded-pill object-cover" /> : getInitial(name)}
      {online !== undefined && (
        <span className={cn('absolute bottom-0 right-0 size-3 rounded-pill border-2 border-surface', online ? 'bg-success' : 'bg-line-strong')} />
      )}
    </span>
  );
}
