import { cn } from '~/utils/cn';

/** Nhãn + ô nhập. as="textarea" cho ô nhiều dòng. */
export default function FormField({ id, label, as: Input = 'input', className, ...props }) {
  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="text-ui font-semibold">{label}</label>
      <Input id={id} className={cn('min-h-control w-full rounded-input border border-line-strong bg-surface px-4 py-2 placeholder:text-fg-muted', className)} {...props} />
    </div>
  );
}
