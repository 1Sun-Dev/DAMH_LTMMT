import Attachment from '~/components/common/messageList/attachment';
import { cn } from '~/utils/cn';

/**
 * Một bong bóng chat. first = tin đầu của một lượt nói, có tên người gửi và góc nhọn.
 * attachment = ảnh/video kèm theo (tin chỉ có file thì text rỗng). viewer = ai đang xem, để tải file đúng token.
 */
export default function MessageBubble({ text, time, name, own, first, pending, attachment, viewer }) {
  return (
    <div
      className={cn(
        'flex max-w-bubble flex-col rounded-bubble px-4 py-2',
        own ? 'self-end bg-primary' : 'self-start bg-surface',
        first && (own ? 'mt-3 rounded-tr-sm' : 'mt-3 rounded-tl-sm'),
        pending && 'border border-dashed border-primary-deep bg-surface',
        attachment && 'gap-1 px-2 pt-2',
      )}
    >
      {!own && first && <span className="text-label font-semibold text-primary-deep">{name}</span>}
      {attachment && <Attachment viewer={viewer} attachment={attachment} />}
      {text && <span className="whitespace-pre-wrap break-words [overflow-wrap:anywhere]">{text}</span>}
      <span className={cn('self-end text-tiny', own && !pending ? 'text-heading' : 'text-fg-muted')}>{time}</span>
    </div>
  );
}
