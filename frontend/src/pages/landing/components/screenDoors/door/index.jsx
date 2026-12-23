import { cn } from '~/utils/cn';

/** Một cánh cửa = một phòng ban. Màn rộng là cửa đứng, điện thoại là hàng ngang. */
export default function Door({ department, selected, onSelect }) {
  const { name, hint, Icon } = department;
  return (
    <button
      type="button"
      aria-pressed={selected}
      onClick={() => onSelect(department)}
      className={cn(
        'relative flex w-full min-w-0 items-center gap-4 rounded-tile border px-4 py-2 text-left transition-colors duration-150 md:h-door md:flex-col md:items-start md:justify-between md:rounded-b-none md:border-b-0 md:p-5',
        selected ? 'border-primary bg-primary' : 'border-line-strong bg-surface hover:bg-primary-soft',
      )}
    >
      <Icon className="size-6 shrink-0 md:size-8" aria-hidden="true" />
      <span className="min-w-0">
        <span className="block text-card-title">{name}</span>
        <span className={cn('hidden text-label sm:block', selected ? 'text-heading' : 'text-fg-muted')}>{hint}</span>
      </span>
      {/* Tay nắm cửa */}
      <span className="absolute right-4 top-1/2 size-knob -translate-y-1/2 rounded-pill bg-heading" aria-hidden="true" />
    </button>
  );
}
