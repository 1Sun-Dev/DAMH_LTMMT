import { getReceipt } from '~/components/common/messageList/getReceipt';
import MessageActions from '~/components/common/messageList/messageActions';
import MessageBubble from '~/components/common/messageList/messageBubble';
import RemoveAction from '~/components/common/messageList/removeAction';
import ReplyQuote from '~/components/common/messageList/replyQuote';
import UploadBubble from '~/components/common/messageList/uploadBubble';
import { useStickToBottom } from '~/components/common/messageList/useStickToBottom';
import { formatDateTime } from '~/utils/formatDateTime';
import { formatTime } from '~/utils/formatTime';
import { canRecall, messageKey } from '~/utils/messages';

function SystemLine({ children }) {
  return <p className="my-1 max-w-prose self-center text-center text-tiny text-fg-muted">{children}</p>;
}

function Messages({ session, mine, receipt, actions, focused, onJump }) {
  const { id: sessionId, messages, pinnedId, agentSince } = session;

  return messages.map((message, index) => {
    if (message.from === 'system') return <SystemLine key={message.id}>{message.text}</SystemLine>;
    const previous = messages[index - 1];
    const own = message.from === mine;
    const key = messageKey(sessionId, message.id);
    const original = message.replyTo && messages.find((item) => item.id === message.replyTo);
    const pinned = message.id === pinnedId;
    return (
      <MessageBubble
        key={message.id}
        id={`message-${key}`}
        text={message.text}
        time={message.id === receipt?.id ? `${formatTime(message.ts)} · ${receipt.label}` : formatTime(message.ts)}
        name={message.name}
        own={own}
        first={previous?.from !== message.from || previous?.name !== message.name}
        attachment={message.attachment}
        viewer={mine}
        recalled={message.recalled}
        removed={Boolean(message.removedBy)}
        internal={message.internal}
        reactions={message.reactions}
        focused={focused === key}
        quote={original && <ReplyQuote message={original} onJump={() => onJump(messageKey(sessionId, original.id))} />}
      >
        {actions?.react && !message.recalled && !message.internal && (
          <MessageActions
            own={own}
            pinned={pinned}
            myReaction={message.reactions?.[mine]}
            onReact={(reaction) => actions.react(sessionId, message.id, reaction)}
            onReply={() => actions.reply(message.id)}
            onPin={() => actions.pin(sessionId, pinned ? 0 : message.id)}
            onRecall={canRecall(message, mine, agentSince) ? () => actions.recall(sessionId, message.id) : null}
            onRemove={actions.remove ? () => actions.remove(sessionId, message.id) : null}
          />
        )}
        {/* Quản lý đang xem mà chưa tiếp quản: chỉ có nút gỡ tin */}
        {actions?.remove && !actions.react && !message.recalled && !message.internal && (
          <RemoveAction own={own} onRemove={() => actions.remove(sessionId, message.id)} />
        )}
      </MessageBubble>
    );
  });
}

/** "Cuộc chat 27/12 17:18, phòng Tư vấn, đang mở". Màn khách chỉ xem một phòng nên server không gửi tên phòng. */
function getPastTitle({ createdAt, departmentName, open }) {
  const room = departmentName && `phòng ${departmentName}`;
  return [`Cuộc chat ${formatDateTime(createdAt)}`, room, open && 'đang mở'].filter(Boolean).join(', ');
}

/** Một cuộc chat cũ, chỉ để đọc. Mã tin đánh lại từ đầu ở mỗi cuộc nên mỗi cuộc phải là một khối riêng. */
function PastSession({ session, ...rest }) {
  const title = getPastTitle(session);
  return (
    <section aria-label={title} className="flex flex-col gap-1 border-b border-line pb-4">
      <SystemLine>{title}</SystemLine>
      <Messages session={session} {...rest} />
    </section>
  );
}

/**
 * Danh sách tin. React tự escape nội dung nên không bị XSS.
 * mine = 'customer' | 'agent': phía của người đang xem. pending = tin trong outbox chưa được xác nhận.
 * seenUpTo = bên kia đã đọc tới tin số mấy. past = các cuộc chat cũ, vẽ phía trên cuộc hiện tại.
 * actions = {react, reply, pin, recall, remove?}, hoặc chỉ {remove} (quản lý chưa tiếp quản), null là chỉ đọc.
 * focused = tin đang được nhảy tới.
 */
export default function MessageList({ session, pending, mine, note, typingName, closed, seenUpTo, past = [], uploads = [], actions, focused, onJump }) {
  const { messages } = session;
  const last = messages[messages.length - 1];
  const lastKey = `${last?.id}${last?.recalled}${JSON.stringify(last?.reactions)}`; // thả cảm xúc làm tin cuối cao thêm
  const { box, onScroll, onLoadCapture } = useStickToBottom(`${past.length}|${lastKey}|${typingName}|${closed}`, pending.length + uploads.length);

  return (
    <div ref={box} onScroll={onScroll} onLoadCapture={onLoadCapture} role="log" aria-label="Nội dung chat" tabIndex={0} className="flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto overflow-x-hidden bg-canvas p-3 -outline-offset-2 md:p-5">
      <div className="mt-auto" />
      {past.map((item) => <PastSession key={item.id} session={item} mine={mine} focused={focused} onJump={onJump} />)}
      {note && <SystemLine>{note}</SystemLine>}
      <Messages session={session} mine={mine} receipt={getReceipt(messages, mine, seenUpTo)} actions={actions} focused={focused} onJump={onJump} />
      {pending.map((item) => (
        <MessageBubble key={item.cid} text={item.text} time={closed ? 'chưa gửi được' : 'đang gửi'} own pending />
      ))}
      {uploads.map((upload) => <UploadBubble key={upload.cid} upload={upload} />)}
      {typingName && <p className="mt-2 text-label text-fg-muted">{typingName} <span className="motion-safe:animate-pulse">đang gõ…</span></p>}
    </div>
  );
}
