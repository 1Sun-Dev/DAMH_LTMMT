import Attachment from '~/components/common/messageList/attachment';
import { cn } from '~/utils/cn';
import { RECALLED, REMOVED } from '~/utils/messages';
import { listReactions } from '~/utils/reactions';

function ReactionMark({ reactions }) {
  const items = listReactions(reactions);
  if (!items.length) return null;
  return (
    <span className="absolute -bottom-3 right-2 flex gap-1 rounded-pill border border-line bg-surface px-2 text-label">
      {items.map(({ name, icon, label, count }) => (
        <span key={name} role="img" aria-label={`${label}: ${count}`} title={label}>{icon}{count > 1 && count}</span>
      ))}
    </span>
  );
}

/**
 * Một bong bóng chat. first = tin đầu của một lượt nói, có tên người gửi và góc nhọn.
 * attachment = ảnh/video kèm theo (tin chỉ có file thì text rỗng). viewer = ai đang xem, để tải file đúng token.
 * quote = đoạn trích khi trả lời, children = các nút thao tác; do MessageList truyền vào. focused = đang được nhảy tới.
 */
export default function MessageBubble({ id, text, time, name, own, first, pending, attachment, viewer, recalled, removed, internal, reactions, quote, focused, children }) {
  const hasReaction = Object.keys(reactions ?? {}).length > 0;
  return (
    <div id={id} className={cn('group relative flex max-w-bubble', own ? 'self-end' : 'self-start', first && 'mt-3', hasReaction && 'mb-4')}>
      <div
        className={cn(
          'flex min-w-0 flex-col rounded-bubble px-4 py-2',
          own ? 'bg-primary' : 'bg-surface',
          first && (own ? 'rounded-tr-sm' : 'rounded-tl-sm'),
          pending && 'border border-dashed border-primary-deep bg-surface',
          recalled && 'border border-line bg-canvas',
          internal && 'border border-warning bg-warning-soft',
          attachment && 'gap-1 px-2 pt-2',
          focused && 'outline outline-2 outline-offset-2 outline-primary-deep',
        )}
      >
        {!own && first && <span className="text-label font-semibold text-primary-deep">{name}</span>}
        {internal && <span className="text-tiny font-semibold text-warning">Nội bộ · khách không thấy</span>}
        {quote}
        {attachment && <Attachment viewer={viewer} attachment={attachment} />}
        {recalled && <span className="italic text-fg-muted">{removed ? REMOVED : RECALLED}</span>}
        {text && <span className="whitespace-pre-wrap break-words [overflow-wrap:anywhere]">{text}</span>}
        <span className={cn('self-end text-tiny', own && !pending && !recalled ? 'text-heading' : 'text-fg-muted')}>{time}</span>
      </div>
      <ReactionMark reactions={reactions} />
      {children}
    </div>
  );
}
