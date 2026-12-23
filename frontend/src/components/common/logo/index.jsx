import { ChatBubbleLeftIcon } from '@heroicons/react/24/solid';
import { Link } from 'react-router-dom';

import { cn } from '~/utils/cn';
import { ROUTES } from '~/utils/routes';

export default function Logo({ className }) {
  return (
    <Link to={ROUTES.landing} className={cn('inline-flex shrink-0 items-center gap-2 text-card-title text-heading transition-colors delay-200 duration-300', className)}>
      <span className="grid size-8 place-items-center rounded-input bg-primary text-heading"><ChatBubbleLeftIcon className="size-4" aria-hidden="true" /></span>
      Chat hỗ trợ
    </Link>
  );
}
