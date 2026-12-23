import { cn } from '~/utils/cn';
import { getInitial } from '~/utils/getInitial';

/** Ảnh đại diện chữ cái. Có truyền online thì hiện thêm chấm trạng thái. */
export default function Avatar({ name, online, className }) {
  return (
    <span className={cn('relative grid size-control shrink-0 place-items-center rounded-pill bg-track font-semibold text-heading', className)} aria-hidden="true">
      {getInitial(name)}
      {online !== undefined && (
        <span className={cn('absolute bottom-0 right-0 size-3 rounded-pill border-2 border-surface', online ? 'bg-success' : 'bg-line-strong')} />
      )}
    </span>
  );
}
