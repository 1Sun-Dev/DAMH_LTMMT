import { CheckIcon } from '@heroicons/react/24/outline';
import { m } from 'framer-motion';
import { Link } from 'react-router-dom';

import { Button } from '~/components/ui/button';
import LiftItem from '~/pages/landing/components/liftItem';
import { getChatPath } from '~/utils/routes';

export default function StoryText({ screen, direction, department }) {
  return (
    <m.div initial="enter" animate="center" exit="exit" className="md:pr-4">
      <LiftItem order={0} count={3} direction={direction}><h2 className="text-balance text-2xl font-extrabold md:text-landing-screen">{screen.title}</h2></LiftItem>
      <LiftItem order={1} count={3} direction={direction}><p className="mt-2 max-w-prose text-ui text-fg-muted md:mt-4 md:text-lg">{screen.body}</p></LiftItem>
      <LiftItem order={2} count={3} direction={direction}>
        <ul className="mt-2 grid gap-1 md:mt-6 md:gap-3">
          {screen.points.map((point) => (
            <li key={point} className="flex gap-2 text-ui md:text-base"><CheckIcon className="mt-0.5 size-5 shrink-0 text-primary-deep" aria-hidden="true" />{point}</li>
          ))}
        </ul>
        {screen.closing && <Button asChild size="lg" className="mt-4"><Link to={getChatPath(department.id)}>Chat với phòng {department.name}</Link></Button>}
      </LiftItem>
    </m.div>
  );
}
