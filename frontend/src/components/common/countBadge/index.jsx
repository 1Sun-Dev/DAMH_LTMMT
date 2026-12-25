import { cn } from '~/utils/cn';

export default function CountBadge({ count, label = 'tin chưa đọc', className }) {
  if (!count) return null;
  return (
    <span className={cn('inline-grid h-5 min-w-5 place-items-center rounded-pill bg-danger px-1 text-tiny font-semibold text-surface', className)}>
      {count}
      <span className="sr-only"> {label}</span>
    </span>
  );
}
