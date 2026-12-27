import { ChatBubbleLeftRightIcon, EnvelopeIcon, QueueListIcon, SignalIcon, UsersIcon } from '@heroicons/react/24/outline';
import { useState } from 'react';
import { useSelector } from 'react-redux';

import ConfirmDialog from '~/components/common/confirmDialog';
import Notice from '~/components/common/notice';
import { useDocumentTitle } from '~/hooks/useDocumentTitle';
import ChatLayout from '~/layouts/chatLayout';
import ChatMonitor from '~/pages/agent/components/managerDesk/chatMonitor';
import NetworkPanel from '~/pages/agent/components/managerDesk/networkPanel';
import QueueBoard from '~/pages/agent/components/managerDesk/queueBoard';
import StaffPanel from '~/pages/agent/components/managerDesk/staffPanel';
import NavRail from '~/pages/agent/components/navRail';
import NoteList from '~/pages/agent/components/noteList';
import { groupByDepartment } from '~/pages/agent/helpers';
import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';

/** Bàn của quản lý: xem hàng đợi mọi phòng, cuộc chat đang diễn ra, nhân viên và điểm sao, lời nhắn, số liệu mạng. Quản lý không nhận khách. */
export default function ManagerDesk() {
  useDocumentTitle('Quản lý hỗ trợ');
  const { queue, agents, notes, departments, me, maxSessions, connected, notice, createdAgent, watched, activeChats } = useSelector(selectAgent);
  const chat = useChat();
  const [tab, setTab] = useState('queues');
  const [ask, setAsk] = useState(null);
  const tabs = [
    { id: 'queues', label: 'Hàng đợi', Icon: QueueListIcon, badge: queue.length, badgeLabel: 'khách đang chờ' },
    { id: 'chats', label: 'Cuộc chat', Icon: ChatBubbleLeftRightIcon },
    { id: 'staff', label: 'Nhân viên', Icon: UsersIcon },
    { id: 'notes', label: 'Lời nhắn', Icon: EnvelopeIcon, badge: notes.length, badgeLabel: 'lời nhắn chưa xử lý' },
    { id: 'network', label: 'Mạng', Icon: SignalIcon },
  ];

  // Rời mục Cuộc chat thì thôi xem, để server không gửi tin nhắn không ai đọc
  const changeTab = (id) => {
    if (watched && id !== 'chats') chat.stopWatching();
    setTab(id);
  };

  const askLogout = () => setAsk({ title: 'Đăng xuất?', body: 'Nhân viên và khách đang chat không bị ảnh hưởng.', action: 'Đăng xuất', onOk: chat.logout });

  const changeLock = (agent) => {
    if (agent.disabled) {
      chat.setAgentDisabled(agent.username, false);
      return;
    }
    setAsk({
      title: `Khóa tài khoản ${agent.name}?`,
      body: 'Người này bị đăng xuất ngay. Khách họ đang chat được đưa lên đầu hàng đợi.',
      action: 'Khóa tài khoản',
      onOk: () => chat.setAgentDisabled(agent.username, true),
    });
  };

  return (
    <ChatLayout>
      <NavRail me={me} connected={connected} tabs={tabs} tab={tab} onTab={changeTab} onLogout={askLogout} />
      {tab === 'chats' ? <ChatMonitor /> : (
        <main className="min-w-0 flex-1 overflow-y-auto">
          <Notice connected={connected} text={notice} />
          <div className="mx-auto max-w-content px-4 pb-8 pt-6 md:px-8">
            <h1 className="px-4 text-page-title">{tabs.find((item) => item.id === tab).label}</h1>
            {tab === 'queues' && <QueueBoard rooms={groupByDepartment(departments, queue, agents, activeChats)} departments={departments} />}
            {tab === 'staff' && <StaffPanel key={createdAgent} agents={agents} departments={departments} max={maxSessions} onCreate={chat.createAgent} onLock={changeLock} />}
            {tab === 'notes' && <NoteList title="Cần liên hệ lại" notes={notes} departments={departments} onDone={chat.finishNote} />}
            {tab === 'network' && <NetworkPanel />}
          </div>
        </main>
      )}
      <ConfirmDialog ask={ask} onClose={() => setAsk(null)} />
    </ChatLayout>
  );
}
