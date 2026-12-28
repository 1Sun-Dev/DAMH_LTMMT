import { useState } from 'react';
import { useSelector } from 'react-redux';

import Avatar from '~/components/common/avatar';
import Composer from '~/components/common/composer';
import ConfirmDialog from '~/components/common/confirmDialog';
import MessageList from '~/components/common/messageList';
import Notice from '~/components/common/notice';
import { Button } from '~/components/ui/button';
import ChatLayout, { ChatPane } from '~/layouts/chatLayout';
import EndedPanel from '~/pages/customer/components/customerChat/endedPanel';
import NotePanel from '~/pages/customer/components/customerChat/notePanel';
import RatingForm from '~/pages/customer/components/customerChat/ratingForm';
import RequestPanel from '~/pages/customer/components/customerChat/requestPanel';
import WaitingNotice from '~/pages/customer/components/customerChat/waitingNotice';
import DepartmentList from '~/pages/customer/components/departmentList';
import LeaveButton from '~/pages/customer/components/leaveButton';
import MyProfile from '~/pages/customer/components/myProfile';
import { getChatHeading, hasMetAgent } from '~/pages/customer/helpers';
import { useHistory } from '~/pages/customer/hooks/useHistory';
import { useChat } from '~/services/chatContext';
import { selectCustomer } from '~/store/slices/customerSlice';

/** Cuộc chat của phòng đang xem: cột trái là phòng ban và yêu cầu của mình, bên phải là khung chat. */
export default function CustomerChat({ session }) {
  const { outbox, uploads, drafts, connected, notice } = useSelector(selectCustomer);
  const chat = useChat();
  const past = useHistory(session.department, session.id);
  const [ask, setAsk] = useState(null);
  const ended = session.status === 'ended';
  const active = session.status === 'active';
  const { title, subtitle } = getChatHeading(session, connected);

  const askEnd = () => setAsk({ title: 'Kết thúc phiên chat?', body: 'Bạn sẽ không nhắn tiếp được trong phiên này.', action: 'Kết thúc', onOk: chat.end });

  const pending = outbox.filter((item) => item.sid === session.id);
  const choose = (department) => chat.chooseDepartment(department.id);

  const actions = (
    <>
      {!ended && <Button variant="outline" className="px-4" onClick={askEnd}>Kết thúc</Button>}
      <MyProfile />
      <LeaveButton />
    </>
  );

  return (
    <ChatLayout>
      <RequestPanel session={session} onDepartment={choose} />
      <ChatPane title={title} subtitle={subtitle} leading={active && <Avatar name={title} image={session.agentAvatar} online={connected && session.agentOnline} />} actions={actions}>
        <Notice connected={connected} text={notice} />
        <DepartmentList value={session.department} onSelect={choose} className="auto-cols-max grid-flow-col overflow-x-auto border-b border-line p-2 md:hidden" />
        {session.status === 'waiting' && <WaitingNotice session={session} />}
        {session.status === 'waiting' && <NotePanel key={`note-${session.id}`} departmentOnline={session.deptOnline} />}
        <MessageList key={`messages-${session.id}`} past={past} messages={session.messages} pending={pending} mine="customer" typingName={active && session.typing ? title : null} closed={ended} seenUpTo={session.seenByAgent} uploads={uploads.filter((item) => item.sid === session.id)} />
        {ended && hasMetAgent(session) && <RatingForm key={`rating-${session.id}`} rating={session.rating} />}
        {ended && !hasMetAgent(session) && <EndedPanel />}
        {!ended && <Composer value={drafts[session.department] ?? ''} label="Nhập tin nhắn" onChange={(text) => chat.setDraft(session.department, text)} onSend={chat.send} onAttach={chat.sendFile} />}
      </ChatPane>
      <ConfirmDialog ask={ask} onClose={() => setAsk(null)} />
    </ChatLayout>
  );
}
