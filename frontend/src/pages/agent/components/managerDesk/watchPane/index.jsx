import { ArrowLeftIcon } from '@heroicons/react/24/outline';

import MessageList from '~/components/common/messageList';
import Notice from '~/components/common/notice';
import { Button } from '~/components/ui/button';
import { ChatPane } from '~/layouts/chatLayout';
import TransferMenu from '~/pages/agent/components/agentChatPane/transferMenu';

/**
 * Quản lý đọc một cuộc chat và giao cho người khác. Cố ý không có ô nhập, để khách không bị hai người trả lời.
 * chat = dòng tương ứng trong danh sách đang diễn ra; không còn dòng đó nghĩa là cuộc chat đã kết thúc hoặc về hàng đợi.
 */
export default function WatchPane({ session, chat, agents, departments, max, connected, notice, onAssign, onClose }) {
  const subtitle = chat ? `Đang chat với ${chat.agentName}` : 'Không còn nhân viên phụ trách';

  const leading = (
    <Button variant="ghost" size="icon" aria-label="Về danh sách" className="md:hidden" onClick={onClose}>
      <ArrowLeftIcon className="size-5" aria-hidden="true" />
    </Button>
  );

  const actions = (
    <>
      {chat && (
        <TransferMenu
          label="Giao cho"
          colleagues={agents.filter((agent) => agent.username !== chat.agent && !agent.disabled)}
          departments={departments}
          max={max}
          onAgent={(username) => onAssign(session.id, username)}
        />
      )}
      <Button variant="outline" className="hidden px-4 md:inline-flex" onClick={onClose}>Đóng</Button>
    </>
  );

  return (
    <ChatPane title={session.customerName} subtitle={subtitle} leading={leading} actions={actions}>
      <Notice connected={connected} text={notice} />
      <MessageList messages={session.messages} pending={[]} mine="agent" />
      <p className="border-t border-line px-5 py-3 text-center text-label text-fg-muted">Bạn chỉ xem, khách không thấy bạn ở đây.</p>
    </ChatPane>
  );
}
