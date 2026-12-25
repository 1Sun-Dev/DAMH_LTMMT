import { CheckIcon } from '@heroicons/react/24/outline';
import { m } from 'framer-motion';

import LiftItem from '~/pages/landing/components/liftItem';
import LiftScreen from '~/pages/landing/components/liftScreen';
import { GUARDS, MESSAGE_PATH } from '~/pages/landing/constants';

const STOP_SECONDS = 0.7;

/** Phần kỹ thuật: tin nhắn chạy qua từng chặng, chặng nào tới lượt thì sáng lên. */
export default function ScreenPath({ direction }) {
  return (
    <LiftScreen>
      <div className="mx-auto flex min-h-full max-w-content flex-col justify-center gap-4 pb-6 pl-5 pr-9 pt-20 text-surface md:gap-12 md:px-12 md:pb-16">
        <LiftItem order={0} count={3} direction={direction}>
          <h2 className="text-2xl font-extrabold md:text-landing-screen">Một tin nhắn đi đường nào?</h2>
          <p className="mt-2 hidden text-surface/80 md:block">Dành cho ai tò mò phía sau khung chat.</p>
        </LiftItem>
        <LiftItem order={1} count={3} direction={direction}>
          <ol className="grid lg:grid-cols-4">
            {MESSAGE_PATH.map((stop, index) => {
              const delay = 0.5 + index * STOP_SECONDS;
              const isLast = index === MESSAGE_PATH.length - 1;
              return (
                <li key={stop.title} className="relative pb-3 pl-7 lg:pb-0 lg:pl-0 lg:pr-6 lg:pt-8">
                  <span className="absolute left-0 top-2 size-3 rounded-pill bg-surface/30 lg:top-0" aria-hidden="true" />
                  <m.span className="absolute left-0 top-2 size-3 rounded-pill bg-primary lg:top-0" initial={{ scale: 0 }} animate={{ scale: [0, 1.8, 1] }} transition={{ delay, duration: 0.4 }} aria-hidden="true" />
                  {!isLast && (
                    <m.span
                      className="absolute bottom-0 left-1 top-6 w-1 origin-top-left rounded-pill bg-primary lg:bottom-auto lg:left-5 lg:right-2 lg:top-1 lg:h-1 lg:w-auto"
                      initial={{ scale: 0 }} animate={{ scale: 1 }} transition={{ delay: delay + 0.2, duration: STOP_SECONDS - 0.2 }} aria-hidden="true"
                    />
                  )}
                  <h3 className="text-card-title">{stop.title}</h3>
                  <p className="mt-1 text-ui text-surface/80 md:text-base">{stop.body}</p>
                </li>
              );
            })}
          </ol>
        </LiftItem>
        <LiftItem order={2} count={3} direction={direction}>
          <ul className="grid gap-1.5 border-t border-surface/30 pt-4 lg:grid-cols-3 lg:gap-6 lg:pt-6">
            {GUARDS.map((guard) => (
              <li key={guard} className="flex gap-2 text-ui md:text-base"><CheckIcon className="mt-0.5 size-5 shrink-0 text-primary" aria-hidden="true" />{guard}</li>
            ))}
          </ul>
        </LiftItem>
      </div>
    </LiftScreen>
  );
}
