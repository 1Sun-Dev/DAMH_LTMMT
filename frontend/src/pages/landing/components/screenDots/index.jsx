import { ChevronDownIcon } from '@heroicons/react/24/outline';

import { SCREENS } from '~/pages/landing/constants';
import { cn } from '~/utils/cn';

/** Cột chấm bên phải để nhảy tới màn bất kỳ, và nút gợi ý màn kế tiếp ở đáy. */
export default function ScreenDots({ index, dark, onSelect }) {
  const next = SCREENS[index + 1];
  return (
    <nav aria-label="Các màn giới thiệu" className={cn('transition-colors delay-200 duration-300', dark ? 'text-surface' : 'text-heading')}>
      <ul className="fixed right-0 top-1/2 z-20 -translate-y-1/2 md:right-3">
        {SCREENS.map((screen, position) => (
          <li key={screen.id}>
            <button type="button" aria-label={screen.name} aria-current={position === index ? 'step' : undefined} onClick={() => onSelect(position)} className="grid size-6 place-items-center">
              <span className={cn('w-1.5 rounded-pill transition-all duration-300', position === index ? 'h-5 bg-primary' : 'h-1.5 bg-current opacity-40')} />
            </button>
          </li>
        ))}
      </ul>
      {next && index > 0 && (
        <button type="button" onClick={() => onSelect(index + 1)} className="fixed bottom-4 left-1/2 z-20 hidden -translate-x-1/2 items-center gap-2 rounded-pill px-4 py-2 text-label font-semibold md:inline-flex">
          {next.name}<ChevronDownIcon className="size-4" aria-hidden="true" />
        </button>
      )}
    </nav>
  );
}
