import { ArrowLeftIcon } from '@heroicons/react/24/outline';
import { useState } from 'react';
import { useSelector } from 'react-redux';

import Avatar from '~/components/common/avatar';
import ChatBody from '~/components/common/chatBody';
import Notice from '~/components/common/notice';
import SearchButton from '~/components/common/searchButton';
import { Button } from '~/components/ui/button';
import { ChatPane } from '~/layouts/chatLayout';
import TransferMenu from '~/pages/agent/components/agentChatPane/transferMenu';
import { groupByDepartment } from '~/pages/agent/helpers';
import { useCustomerHistory } from '~/pages/agent/hooks';
import { useChat } from '~/services/chatContext';
import { formatContact } from '~/utils/formatContact';
import { selectAgent } from '~/store/slices/agentSlice';

/** Khung chat với một khách. onAsk mở hộp hỏi lại. */
export default function AgentChatPane({ session, onAsk }) {
  const { connected, notice, agents, queue, departments, me, outbox, uploads, drafts, templates } = useSelector(selectAgent);
  const chat = useChat();
  const { id, customerName, closed } = session;
  const [searching, setSearching] = useState(false);
  const past = useCustomerHistory(id, Boolean(closed));
  const contact = formatContact(session.customerPhone, session.customerEmail);
  const subtitle = [session.issue, contact].filter(Boolean).join(' · '); // số điện thoại, email để gọi lại khách

  const askEnd = () =>
    onAsk({
      title: `Kết thúc phiên với ${customerName}?`,
      body: 'Khách sẽ được mời đánh giá, và chỗ trống được giao cho người chờ tiếp theo.',
      action: 'Kết thúc',
      onOk: () => chat.end(id),
    });

  const leading = (
    <>
      <Button variant="ghost" size="icon" aria-label="Về danh sách" className="md:hidden" onClick={() => chat.select(null)}>
        <ArrowLeftIcon className="size-5" aria-hidden="true" />
      </Button>
      <Avatar name={customerName} image={session.customerAvatar} online={connected && !closed && session.customerOnline} className="hidden md:grid" />
    </>
  );

  const composer = closed ? null : {
    value: drafts[id] ?? '',
    label: `Nhắn cho ${customerName}`,
    onChange: (text) => chat.setDraft(id, text),
    onSend: (text, replyTo) => chat.send(id, text, replyTo),
    onAttach: (file) => chat.sendFile(id, file),
    templates,
  };

  const mainActions = closed ? (
    <Button variant="outline" className="px-4" onClick={() => chat.closeSession(id)}>Đóng</Button>
  ) : (
    <>
      <TransferMenu
        colleagues={agents.filter((agent) => agent.username !== me.username)}
        rooms={groupByDepartment(departments, queue, agents).filter((room) => !room.hidden && room.id !== session.department)}
        departments={departments}
        onAgent={(username) => chat.transfer(id, username)}
        onDepartment={(departmentId) => chat.transferToDepartment(id, departmentId)}
      />
      <Button variant="outline" className="px-4" onClick={askEnd}>Kết thúc</Button>
    </>
  );

  const actions = (
    <>
      <SearchButton searching={searching} onToggle={() => setSearching(!searching)} />
      {mainActions}
    </>
  );

  return (
    <ChatPane title={customerName} subtitle={closed || subtitle} leading={leading} actions={actions}>
      <Notice connected={connected} text={notice} />
      <ChatBody
        session={session}
        mine="agent"
        past={past}
        pending={outbox.filter((item) => item.sid === id)}
        uploads={uploads.filter((item) => item.sid === id)}
        note={session.note}
        typingName={session.typing ? customerName : null}
        closed={Boolean(closed)}
        seenUpTo={session.seenByCustomer}
        composer={composer}
        searching={searching}
        onSearchEnd={() => setSearching(false)}
      />
    </ChatPane>
  );
}
