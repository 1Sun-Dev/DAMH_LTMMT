import { useState } from 'react';
import { useSelector } from 'react-redux';

import Avatar from '~/components/common/avatar';
import ChatBody from '~/components/common/chatBody';
import ConfirmDialog from '~/components/common/confirmDialog';
import Notice from '~/components/common/notice';
import SearchButton from '~/components/common/searchButton';
import { Button } from '~/components/ui/button';
import ChatLayout, { ChatPane } from '~/layouts/chatLayout';
import EndedPanel from '~/pages/customer/components/customerChat/endedPanel';
import NotePanel from '~/pages/customer/components/customerChat/notePanel';
import RatingForm from '~/pages/customer/components/customerChat/ratingForm';
import RequestPanel from '~/pages/customer/components/customerChat/requestPanel';
import WaitingNotice from '~/pages/customer/components/customerChat/waitingNotice';
import DepartmentList from '~/pages/customer/components/departmentList';
import HoursNotice from '~/pages/customer/components/hoursNotice';
import LeaveButton from '~/pages/customer/components/leaveButton';
import MyProfile from '~/pages/customer/components/myProfile';
import { getChatHeading, hasMetAgent } from '~/pages/customer/helpers';
import { useHistory } from '~/pages/customer/hooks/useHistory';
import { useChat } from '~/services/chatContext';
import { selectCustomer } from '~/store/slices/customerSlice';

/** Cuộc chat của phòng đang xem: cột trái là phòng ban và yêu cầu của mình, bên phải là khung chat. */
export default function CustomerChat({ session }) {
  const { outbox, uploads, drafts, connected, notice, hours } = useSelector(selectCustomer);
  const chat = useChat();
  const past = useHistory(session.department, session.id);
  const [ask, setAsk] = useState(null);
  const [searching, setSearching] = useState(false);
  const ended = session.status === 'ended';
  const active = session.status === 'active';
  const { title, subtitle } = getChatHeading(session, connected);

  const askEnd = () => setAsk({ title: 'Kết thúc phiên chat?', body: 'Bạn sẽ không nhắn tiếp được trong phiên này.', action: 'Kết thúc', onOk: chat.end });

  const pending = outbox.filter((item) => item.sid === session.id);
  const choose = (department) => chat.chooseDepartment(department.id);

  const composer = ended ? null : {
    value: drafts[session.department] ?? '',
    label: 'Nhập tin nhắn',
    onChange: (text) => chat.setDraft(session.department, text),
    onSend: chat.send,
    onAttach: chat.sendFile,
  };

  const actions = (
    <>
      <SearchButton searching={searching} onToggle={() => setSearching(!searching)} />
      {!ended && <Button variant="outline" className="px-4" onClick={askEnd}>Kết thúc</Button>}
      <MyProfile />
      <LeaveButton />
    </>
  );

  return (
    <ChatLayout>
      <RequestPanel session={session} onDepartment={choose} />
      <ChatPane title={title} subtitle={subtitle} leading={active && <Avatar name={title} image={session.agentAvatar} online={connected && session.agentOnline} className="hidden md:grid" />} actions={actions}>
        <Notice connected={connected} text={notice} />
        <DepartmentList value={session.department} onSelect={choose} className="auto-cols-max grid-flow-col overflow-x-auto border-b border-line p-2 md:hidden" />
        {session.status === 'waiting' && <HoursNotice />}
        {session.status === 'waiting' && hours.open && <WaitingNotice session={session} />}
        {session.status === 'waiting' && <NotePanel key={`note-${session.id}`} departmentOnline={hours.open && session.deptOnline} />}
        <ChatBody
          key={`messages-${session.id}`}
          session={session}
          mine="customer"
          past={past}
          pending={pending}
          uploads={uploads.filter((item) => item.sid === session.id)}
          typingName={active && session.typing ? title : null}
          closed={ended}
          seenUpTo={session.seenByAgent}
          composer={composer}
          searching={searching}
          onSearchEnd={() => setSearching(false)}
        >
          {ended && hasMetAgent(session) && <RatingForm key={`rating-${session.id}`} rating={session.rating} />}
          {ended && !hasMetAgent(session) && <EndedPanel />}
        </ChatBody>
      </ChatPane>
      <ConfirmDialog ask={ask} onClose={() => setAsk(null)} />
    </ChatLayout>
  );
}
