import { Slot } from '@radix-ui/react-slot';
import { cva } from 'class-variance-authority';

import { cn } from '~/utils/cn';

const buttonVariants = cva(
  'inline-flex shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-pill text-ui font-semibold transition-colors duration-150 disabled:pointer-events-none disabled:opacity-50',
  {
    variants: {
      variant: {
        // Nền ngọc sáng nên chữ mực, không dùng chữ trắng
        default: 'bg-primary text-heading hover:bg-primary-hover',
        outline: 'border border-line-strong bg-surface text-heading hover:bg-hover',
        ghost: 'text-heading hover:bg-hover',
        destructive: 'bg-danger text-surface hover:bg-danger-hover',
      },
      size: { default: 'h-control px-5', lg: 'h-12 px-6 text-base', icon: 'size-control' },
    },
    defaultVariants: { variant: 'default', size: 'default' },
  },
);

function Button({ className, variant, size, asChild = false, type = 'button', ...props }) {
  const classes = cn(buttonVariants({ variant, size }), className);
  if (asChild) return <Slot className={classes} {...props} />;
  return <button type={type} className={classes} {...props} />;
}

export { Button, buttonVariants };
