import { StarIcon } from '@heroicons/react/24/solid';
import { m } from 'framer-motion';

import { cn } from '~/utils/cn';

export default function DemoStars({ count }) {
  return (
    <div className="mt-4 shrink-0 rounded-tile bg-surface p-4 text-center">
      <p className="font-semibold">Bạn thấy lần hỗ trợ này thế nào?</p>
      <div className="mt-2 flex justify-center gap-2">
        {[1, 2, 3, 4, 5].map((star) => (
          <m.span key={star} animate={star <= count ? { scale: [1, 1.4, 1] } : { scale: 1 }} transition={{ duration: 0.35 }}>
            <StarIcon className={cn('size-8 transition-colors', star <= count ? 'text-primary' : 'text-track')} />
          </m.span>
        ))}
      </div>
    </div>
  );
}
