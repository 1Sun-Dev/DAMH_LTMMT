import { cn } from '~/utils/cn';

/** Tên và một dòng mô tả, dài quá thì cắt bằng dấu ba chấm. */
export default function PersonText({ name, detail, strong }) {
  return (
    <span className="min-w-0 flex-1 text-left">
      <span className={cn('block truncate', strong ? 'font-bold' : 'font-semibold')}>{name}</span>
      <span className={cn('block truncate text-label', strong ? 'text-heading' : 'text-fg-muted')}>{detail}</span>
    </span>
  );
}
