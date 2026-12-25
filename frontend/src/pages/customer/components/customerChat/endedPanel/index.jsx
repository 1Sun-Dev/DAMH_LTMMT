import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';

/** Phiên kết thúc khi khách chưa gặp ai: không có gì để chấm sao, chỉ mời bắt đầu lại. */
export default function EndedPanel() {
  const chat = useChat();
  return (
    <section className="flex flex-col items-center gap-3 border-t border-line p-5 text-center">
      <p className="text-ui text-fg-muted">Bạn vẫn cần hỗ trợ? Vào hàng lại bất cứ lúc nào.</p>
      <Button variant="outline" onClick={chat.startNew}>Bắt đầu phiên mới</Button>
    </section>
  );
}
