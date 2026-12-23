import { AnimatePresence, m } from 'framer-motion';
import { useState } from 'react';

import DemoChat from '~/pages/landing/components/storyStage/demoChat';
import StoryText from '~/pages/landing/components/storyStage/storyText';
import { EASE_IN, EASE_OUT, LIFT } from '~/pages/landing/constants';
import { enterFrom, exitTo } from '~/pages/landing/helpers/buildLiftVariants';

// Tên trạng thái khác LiftItem để chữ bên trong không bay thêm lần nữa khi cả sân khấu bay
const stageVariants = {
  below: (direction) => ({ y: enterFrom(direction), opacity: 0 }),
  shown: { y: 0, opacity: 1, transition: { duration: LIFT.enter, ease: EASE_OUT } },
  gone: (direction) => ({ y: exitTo(direction), opacity: 0, transition: { duration: LIFT.exit, ease: EASE_IN } }),
};

/** Khung chat mẫu đứng yên qua nhiều màn, chỉ chữ bên cạnh bay đổi: người xem theo đúng một cuộc chat. */
export default function StoryStage({ screen, direction, department }) {
  // Cảnh chỉ đổi khi chữ cũ đã bay hết, để chữ và khung chat không cùng động một lúc
  const [scene, setScene] = useState(screen.scene);
  return (
    <m.section data-screen custom={direction} variants={stageVariants} initial="below" animate="shown" exit="gone" className="absolute inset-0 overflow-y-auto overflow-x-hidden [scrollbar-width:none]">
      <div className="mx-auto grid h-full min-h-stage max-w-content grid-rows-[auto_minmax(0,1fr)] gap-4 pb-6 pl-5 pr-9 pt-20 md:grid-cols-2 md:grid-rows-1 md:items-center md:gap-12 md:px-12 md:pb-16 md:pt-header">
        <div className="grid h-story content-center overflow-hidden md:h-full">
          <AnimatePresence mode="wait" custom={direction} initial={false} onExitComplete={() => setScene(screen.scene)}>
            <StoryText key={screen.id} screen={screen} direction={direction} department={department} />
          </AnimatePresence>
        </div>
        <DemoChat scene={scene} department={department} />
      </div>
    </m.section>
  );
}
