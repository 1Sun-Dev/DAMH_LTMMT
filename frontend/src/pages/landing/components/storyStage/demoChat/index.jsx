import { AnimatePresence, m } from 'framer-motion';

import Avatar from '~/components/common/avatar';
import DemoMessages from '~/pages/landing/components/storyStage/demoMessages';
import DemoStars from '~/pages/landing/components/storyStage/demoStars';
import DemoTicket from '~/pages/landing/components/storyStage/demoTicket';
import { DEMO_SCRIPTS } from '~/pages/landing/constants';
import { getDemoFrame } from '~/pages/landing/helpers/getDemoFrame';
import { useSceneStep } from '~/pages/landing/hooks/useSceneStep';

// Ba cảnh giữa là cùng một đoạn chat nên giữ nguyên tin cũ, chỉ lấy số và chấm sao mới thay cả thân khung
const BODY_OF_SCENE = { queue: 'ticket', rate: 'stars' };
const FADE = { initial: { opacity: 0 }, animate: { opacity: 1 }, exit: { opacity: 0 }, transition: { duration: 0.2 } };

/** Khung chat mẫu. Chỉ để xem, nội dung chính đã có ở phần chữ bên cạnh. */
export default function DemoChat({ scene, department }) {
  const step = useSceneStep(scene);
  const frame = getDemoFrame(scene, step, DEMO_SCRIPTS[department.id]);
  const title = frame.agent ?? `Phòng ${department.name}`;

  return (
    <div role="img" aria-label="Khung chat minh hoạ" className="flex h-full max-h-demo min-h-0 flex-col overflow-hidden rounded-panel border border-line-strong bg-canvas shadow-menu">
      <div className="flex shrink-0 items-center gap-3 border-b border-line bg-surface px-4 py-3">
        <Avatar name={title} />
        <AnimatePresence mode="wait" initial={false}>
          <m.p key={title} {...FADE} className="min-w-0 flex-1 truncate font-semibold">{title}</m.p>
        </AnimatePresence>
        <p className="shrink-0 text-label text-fg-muted">{frame.status}</p>
      </div>
      <AnimatePresence initial={false}>
        {frame.offline && (
          <m.p key="offline" initial={{ height: 0 }} animate={{ height: 'auto' }} exit={{ height: 0 }} transition={{ duration: 0.3 }} className="shrink-0 overflow-hidden bg-warning-soft text-center text-label font-semibold text-warning">
            <span className="block py-2">Mất mạng, đang nối lại…</span>
          </m.p>
        )}
      </AnimatePresence>
      <AnimatePresence mode="wait" initial={false}>
        <m.div key={BODY_OF_SCENE[scene] ?? 'messages'} {...FADE} className="flex min-h-0 flex-1 flex-col justify-end overflow-hidden px-4 pb-4">
          {scene === 'queue' && <DemoTicket number={frame.ticket} departmentName={department.name} />}
          <DemoMessages messages={frame.messages} typing={frame.typing} />
          {scene === 'rate' && <DemoStars count={frame.stars} />}
        </m.div>
      </AnimatePresence>
    </div>
  );
}
