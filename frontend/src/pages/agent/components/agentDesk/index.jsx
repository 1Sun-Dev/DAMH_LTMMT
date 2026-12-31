import { ChatBubbleLeftRightIcon, EnvelopeIcon, UsersIcon } from '@heroicons/react/24/outline';
import { useEffect, useState } from 'react';
import { useSelector } from 'react-redux';

import ConfirmDialog from '~/components/common/confirmDialog';
import Notice from '~/components/common/notice';
import ChatLayout from '~/layouts/chatLayout';
import AgentChatPane from '~/pages/agent/components/agentChatPane';
import AnnouncementBar from '~/pages/agent/components/agentDesk/announcementBar';
import EmptyPane from '~/pages/agent/components/agentDesk/emptyPane';
import PausedBar from '~/pages/agent/components/agentDesk/pausedBar';
import AgentList from '~/pages/agent/components/agentList';
import NavRail from '~/pages/agent/components/navRail';
import NoteList from '~/pages/agent/components/noteList';
import QueueList from '~/pages/agent/components/queueList';
import SessionList from '~/pages/agent/components/sessionList';
import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';
import { cn } from '~/utils/cn';

/** Bàn làm việc kiểu Zalo PC: thanh hẹp, cột danh sách, khung chat. Điện thoại: mở khách nào thì khung chat chiếm cả màn. */
export default function AgentDesk() {
  const { sessions, current, queue, agents, notes, departments, me, maxSessions, connected, notice, announcements } = useSelector(selectAgent);
  const chat = useChat();
  const [tab, setTab] = useState('chats');
  const [ask, setAsk] = useState(null);
  const session = sessions.find((item) => item.id === current);
  const unread = sessions.reduce((total, item) => total + item.unread, 0);
  const myRow = agents.find((agent) => agent.username === me.username);
  const paused = Boolean(myRow?.paused);
  const myMax = myRow?.max ?? maxSessions; // quản lý vừa chỉnh thì danh sách nhân viên có số mới trước
  const hiddenOnPhone = session && 'hidden md:flex';
  const tabs = [
    { id: 'chats', label: 'Khách hàng', Icon: ChatBubbleLeftRightIcon, badge: unread },
    { id: 'notes', label: 'Lời nhắn', Icon: EnvelopeIcon, badge: notes.length, badgeLabel: 'lời nhắn chưa xử lý' },
    { id: 'agents', label: 'Đồng nghiệp', Icon: UsersIcon },
  ];

  useEffect(() => {
    document.title = `${unread ? `(${unread}) ` : ''}Nhân viên hỗ trợ`;
  }, [unread]);

  const askLogout = () =>
    setAsk({
      title: 'Đăng xuất?',
      body: 'Khách bạn đang chat sẽ được đưa lên đầu hàng đợi cho người khác nhận.',
      action: 'Đăng xuất',
      onOk: chat.logout,
    });

  return (
    <ChatLayout>
      <NavRail me={me} connected={connected} tabs={tabs} tab={tab} onTab={setTab} paused={paused} onPause={chat.setPaused} onLogout={askLogout} className={hiddenOnPhone} />
      <aside className={cn('flex min-w-0 flex-1 flex-col overflow-y-auto border-line md:w-column md:flex-none md:border-r', hiddenOnPhone)}>
        {/* Đang mở khách thì khung chat đã có dải báo này */}
        {!session && <Notice connected={connected} text={notice} />}
        <AnnouncementBar announcements={announcements} onRead={chat.readAnnouncement} />
        {paused && <PausedBar onResume={() => chat.setPaused(false)} />}
        {tab === 'chats' && <SessionList sessions={sessions} current={current} max={myMax} onSelect={chat.select} />}
        {tab === 'chats' && <QueueList items={queue} paused={paused} onPick={chat.pickWaiting} />}
        {tab === 'notes' && <NoteList notes={notes} departments={departments} onDone={chat.finishNote} />}
        {tab === 'agents' && <AgentList agents={agents} me={me} departments={departments} />}
      </aside>
      {session ? <AgentChatPane key={session.id} session={session} onAsk={setAsk} /> : <EmptyPane hasSessions={sessions.length > 0} paused={paused} />}
      <ConfirmDialog ask={ask} onClose={() => setAsk(null)} />
    </ChatLayout>
  );
}
