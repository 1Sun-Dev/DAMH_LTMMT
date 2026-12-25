import { m } from 'framer-motion';
import { useState } from 'react';
import { Link } from 'react-router-dom';

import { Button } from '~/components/ui/button';
import LiftItem from '~/pages/landing/components/liftItem';
import LiftScreen from '~/pages/landing/components/liftScreen';
import Door from '~/pages/landing/components/screenDoors/door';
import { DEPARTMENTS, LIFT } from '~/pages/landing/constants';
import { getChatPath, ROUTES } from '~/utils/routes';
import { CUSTOMER_OPEN_CHAT } from '~/utils/storageKeys';

// Mặt sàn chỉ mờ dần, không bay, để cửa có chỗ đứng
const FLOOR = { enter: { opacity: 0 }, center: { opacity: 1, transition: { duration: LIFT.enter } }, exit: { opacity: 0, transition: { duration: LIFT.exit } } };

/** Mở đầu: năm cánh cửa. Khách đang có cuộc chat dở thì được mời vào lại thay vì chọn phòng mới. */
export default function ScreenDoors({ direction, department, onSelect }) {
  const [hasChat] = useState(() => Boolean(localStorage.getItem(CUSTOMER_OPEN_CHAT)));
  return (
    <LiftScreen>
      <div className="flex min-h-full flex-col pt-header">
        <div className="mx-auto flex w-full max-w-content flex-1 flex-col pl-5 pr-9 pt-4 md:px-12">
          <LiftItem order={0} count={6} direction={direction} className="my-auto pb-5 md:pb-8">
            <h1 className="max-w-xl text-balance text-2xl font-extrabold md:text-landing-hero">Gõ đúng cửa, gặp đúng người</h1>
            <p className="mt-2 max-w-lg text-ui text-fg-muted md:mt-4 md:text-lg">Chọn việc bạn cần, nhân viên phòng đó sẽ chat với bạn.</p>
          </LiftItem>
          <div role="group" aria-label="Chọn phòng ban" className="grid gap-2 md:grid-cols-5 md:gap-3">
            {DEPARTMENTS.map((item, index) => (
              <LiftItem key={item.id} order={index + 1} count={6} direction={direction}>
                <Door department={item} selected={item.id === department.id} onSelect={onSelect} />
              </LiftItem>
            ))}
          </div>
        </div>
        <m.div variants={FLOOR} className="mt-4 bg-heading text-surface md:mt-0">
          <div className="mx-auto flex max-w-content items-center justify-between gap-4 py-4 pl-5 pr-9 md:px-12 md:py-6">
            <p aria-live="polite">{hasChat ? 'Bạn đang có một cuộc chat chưa đóng.' : <>Bạn chọn phòng <b>{department.name}</b>.</>}</p>
            <Button asChild size="lg">
              <Link to={hasChat ? ROUTES.chat : getChatPath(department.id)}>{hasChat ? 'Vào lại cuộc chat' : 'Vào chat'}</Link>
            </Button>
          </div>
        </m.div>
      </div>
    </LiftScreen>
  );
}
