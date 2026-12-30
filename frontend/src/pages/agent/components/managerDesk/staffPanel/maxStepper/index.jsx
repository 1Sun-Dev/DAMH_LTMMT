import { MinusIcon, PlusIcon } from '@heroicons/react/24/outline';

import { Button } from '~/components/ui/button';

const HIGHEST = 20; // khớp Config.highestMaxSessions bên server

/** Tăng giảm số khách tối đa máy tự giao cho một nhân viên. Bấm là lưu luôn. */
export default function MaxStepper({ name, max, onChange }) {
  return (
    <div role="group" aria-label={`Số khách tối đa của ${name}`} className="flex items-center rounded-pill border border-line-strong">
      <Button variant="ghost" size="icon" aria-label={`Giảm số khách của ${name}`} disabled={max <= 1} onClick={() => onChange(max - 1)}><MinusIcon className="size-4" aria-hidden="true" /></Button>
      <span className="whitespace-nowrap text-ui">tối đa {max}</span>
      <Button variant="ghost" size="icon" aria-label={`Tăng số khách của ${name}`} disabled={max >= HIGHEST} onClick={() => onChange(max + 1)}><PlusIcon className="size-4" aria-hidden="true" /></Button>
    </div>
  );
}
