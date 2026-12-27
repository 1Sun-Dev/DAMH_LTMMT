import { ChatBubbleLeftEllipsisIcon } from '@heroicons/react/24/outline';

import { getWaitingText } from '~/pages/customer/helpers';

/** Dải trên khung chat lúc chờ: trấn an khách và gợi ý việc làm được ngay. */
export default function WaitingNotice({ session }) {
  const { title, body } = getWaitingText(session);
  return (
    <section aria-live="polite" className="flex items-center gap-4 border-b border-line bg-primary-soft px-5 py-4">
      <span className="grid size-control shrink-0 place-items-center rounded-pill bg-primary text-heading" aria-hidden="true">
        <ChatBubbleLeftEllipsisIcon className="size-6 motion-safe:animate-pulse" />
      </span>
      <div className="min-w-0">
        <p className="font-semibold">{title}</p>
        <p className="text-ui">{body}</p>
      </div>
    </section>
  );
}
