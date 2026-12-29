import { getReceipt } from '~/components/common/messageList/getReceipt';
import MessageBubble from '~/components/common/messageList/messageBubble';
import UploadBubble from '~/components/common/messageList/uploadBubble';
import { useStickToBottom } from '~/components/common/messageList/useStickToBottom';
import { formatDateTime } from '~/utils/formatDateTime';
import { formatTime } from '~/utils/formatTime';

function SystemLine({ children }) {
  return <p className="my-1 max-w-prose self-center text-center text-tiny text-fg-muted">{children}</p>;
}

function Messages({ messages, mine, receipt }) {
  return messages.map((message, index) => {
    if (message.from === 'system') return <SystemLine key={message.id}>{message.text}</SystemLine>;
    const previous = messages[index - 1];
    const first = previous?.from !== message.from || previous?.name !== message.name;
    const time = message.id === receipt?.id ? `${formatTime(message.ts)} · ${receipt.label}` : formatTime(message.ts);
    return (
      <MessageBubble
        key={message.id}
        text={message.text}
        time={time}
        name={message.name}
        own={message.from === mine}
        first={first}
        attachment={message.attachment}
        viewer={mine}
      />
    );
  });
}

/** Một cuộc chat cũ. Mã tin đánh lại từ đầu ở mỗi cuộc nên mỗi cuộc phải là một khối riêng. */
function PastSession({ session, mine }) {
  return (
    <section aria-label={`Cuộc chat ${formatDateTime(session.createdAt)}`} className="flex flex-col gap-1 border-b border-line pb-4">
      <SystemLine>Cuộc chat {formatDateTime(session.createdAt)}</SystemLine>
      <Messages messages={session.messages} mine={mine} />
    </section>
  );
}

/**
 * Danh sách tin. React tự escape nội dung nên không bị XSS.
 * mine = 'customer' | 'agent': phía của người đang xem. pending = tin trong outbox chưa được xác nhận.
 * seenUpTo = bên kia đã đọc tới tin số mấy.
 * past = các cuộc chat cũ, vẽ phía trên cuộc hiện tại. uploads = ảnh/video đang gửi của cuộc này.
 */
export default function MessageList({ messages, pending, mine, note, typingName, closed, seenUpTo, past = [], uploads = [] }) {
  const lastId = messages[messages.length - 1]?.id;
  const { box, onScroll } = useStickToBottom(`${past.length}|${lastId}|${typingName}|${closed}`, pending.length + uploads.length);

  return (
    <div ref={box} onScroll={onScroll} role="log" aria-label="Nội dung chat" tabIndex={0} className="flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto bg-canvas p-3 -outline-offset-2 md:p-5">
      <div className="mt-auto" />
      {past.map((session) => <PastSession key={session.id} session={session} mine={mine} />)}
      {note && <SystemLine>{note}</SystemLine>}
      <Messages messages={messages} mine={mine} receipt={getReceipt(messages, mine, seenUpTo)} />
      {pending.map((item) => (
        <MessageBubble key={item.cid} text={item.text} time={closed ? 'chưa gửi được' : 'đang gửi'} own pending />
      ))}
      {uploads.map((upload) => <UploadBubble key={upload.cid} upload={upload} />)}
      {typingName && <p className="mt-2 text-label text-fg-muted">{typingName} <span className="motion-safe:animate-pulse">đang gõ…</span></p>}
    </div>
  );
}
