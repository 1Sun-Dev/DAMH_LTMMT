import { AnimatePresence, m } from 'framer-motion';

import MessageBubble from '~/components/common/messageList/messageBubble';
import { EASE_OUT } from '~/pages/landing/constants';

// Tin mới nở chiều cao từ 0 nên đẩy tin cũ lên từ từ, không làm tin cũ nhảy giật
const GROW = {
  initial: { height: 0, opacity: 0 },
  animate: { height: 'auto', opacity: 1 },
  exit: { height: 0, opacity: 0 },
  transition: { duration: 0.4, ease: EASE_OUT },
};

function MessageBody({ message }) {
  if (message.system) return <p className="pt-3 text-center text-label text-fg-muted">{message.text}</p>;
  return <MessageBubble text={message.text} time={message.pending ? 'Đang chờ gửi' : '09:41'} name={message.name} own={message.own} pending={message.pending} first />;
}

function TypingDots() {
  return (
    <div className="mt-3 flex gap-1 self-start rounded-bubble bg-surface px-4 py-3">
      {[0, 1, 2].map((dot) => (
        <m.span key={dot} className="size-knob rounded-pill bg-fg-muted" animate={{ opacity: [0.3, 1, 0.3] }} transition={{ duration: 0.7, repeat: 2, delay: dot * 0.15 }} />
      ))}
    </div>
  );
}

export default function DemoMessages({ messages, typing }) {
  return (
    <AnimatePresence initial={false}>
      {messages.map((message) => <m.div key={message.id} {...GROW} className="flex shrink-0 flex-col overflow-hidden"><MessageBody message={message} /></m.div>)}
      {typing && <m.div key="typing" {...GROW} className="flex shrink-0 flex-col overflow-hidden"><TypingDots /></m.div>}
    </AnimatePresence>
  );
}
