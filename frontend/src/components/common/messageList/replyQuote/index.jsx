import { describeMessage } from '~/utils/messages';

/** Đoạn trích tin gốc nằm trên câu trả lời. Bấm vào thì nhảy tới tin gốc. */
export default function ReplyQuote({ message, onJump }) {
  return (
    <button type="button" onClick={onJump} className="mb-1 flex max-w-full flex-col border-l-2 border-primary-deep pl-2 text-left text-label">
      <span className="font-semibold">{message.name}</span>
      <span className="line-clamp-2 break-words [overflow-wrap:anywhere]">{describeMessage(message)}</span>
    </button>
  );
}
