import { useSelector } from 'react-redux';

import Notice from '~/components/common/notice';
import ActiveChatList from '~/pages/agent/components/managerDesk/activeChatList';
import WatchPane from '~/pages/agent/components/managerDesk/watchPane';
import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';
import { cn } from '~/utils/cn';

/** Mục "Cuộc chat" của quản lý: danh sách bên trái, nội dung bên phải. Điện thoại thì mở cuộc nào chiếm cả màn. */
export default function ChatMonitor() {
  const { activeChats, watched, agents, departments, maxSessions, connected, notice } = useSelector(selectAgent);
  const chat = useChat();

  return (
    <>
      <aside className={cn('flex min-w-0 flex-1 flex-col overflow-y-auto border-line md:w-column md:flex-none md:border-r', watched && 'hidden md:flex')}>
        {!watched && <Notice connected={connected} text={notice} />}
        <ActiveChatList chats={activeChats} departments={departments} watchedId={watched?.id} onWatch={chat.watchChat} />
      </aside>
      {watched ? (
        <WatchPane
          key={watched.id}
          session={watched}
          chat={activeChats.find((item) => item.sessionId === watched.id)}
          agents={agents}
          departments={departments}
          max={maxSessions}
          connected={connected}
          notice={notice}
          onAssign={chat.assignChat}
          onClose={chat.stopWatching}
        />
      ) : (
        <main className="hidden flex-1 flex-col items-center justify-center bg-canvas p-6 text-center md:flex">
          <h1 className="text-xl font-bold">Chọn một cuộc chat để xem</h1>
          <p className="mt-1 text-fg-muted">Bạn có thể giao khách cho nhân viên khác khi cần.</p>
        </main>
      )}
    </>
  );
}
