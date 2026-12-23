import { AnimatePresence, domAnimation, LazyMotion, MotionConfig } from 'framer-motion';
import { useState } from 'react';

import { useDocumentTitle } from '~/hooks/useDocumentTitle';
import { Backdrop, LandingNavbar, ScreenDoors, ScreenDots, ScreenPath, StoryStage } from '~/pages/landing/components';
import { DEPARTMENTS, SCREENS } from '~/pages/landing/constants';
import { useStepNavigation } from '~/pages/landing/hooks/useStepNavigation';
import { cn } from '~/utils/cn';

/** Trang giới thiệu ở "/": mỗi màn vừa một khung nhìn. Không nối WebSocket, chỉ dẫn khách sang trang chat. */
export default function LandingPage() {
  useDocumentTitle('Chat hỗ trợ');
  const [department, setDepartment] = useState(DEPARTMENTS[0]);
  const { index, direction, goTo } = useStepNavigation(SCREENS.length);
  const screen = SCREENS[index];
  const dark = Boolean(screen.dark);

  return (
    <LazyMotion features={domAnimation} strict>
      <MotionConfig reducedMotion="user">
        <div className={cn('relative h-dvh overflow-hidden overscroll-none transition-colors delay-200 duration-300', dark ? 'bg-canvas-dark' : 'bg-primary-mist')}>
          <Backdrop screenId={screen.id} />
          <LandingNavbar dark={dark} />
          <main>
            <AnimatePresence mode="wait" custom={direction}>
              {screen.id === 'doors' && <ScreenDoors key="doors" direction={direction} department={department} onSelect={setDepartment} />}
              {screen.scene && <StoryStage key="story" screen={screen} direction={direction} department={department} />}
              {screen.id === 'path' && <ScreenPath key="path" direction={direction} />}
            </AnimatePresence>
          </main>
          <ScreenDots index={index} dark={dark} onSelect={goTo} />
          <p className="sr-only" aria-live="polite">Màn {index + 1} trên {SCREENS.length}: {screen.name}</p>
        </div>
      </MotionConfig>
    </LazyMotion>
  );
}
