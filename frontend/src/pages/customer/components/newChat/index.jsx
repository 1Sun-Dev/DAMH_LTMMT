import { useState } from 'react';
import { useSelector } from 'react-redux';

import ChatBody from '~/components/common/chatBody';
import Notice from '~/components/common/notice';
import SearchButton from '~/components/common/searchButton';
import ChatLayout, { ChatPane } from '~/layouts/chatLayout';
import DepartmentList from '~/pages/customer/components/departmentList';
import HoursNotice from '~/pages/customer/components/hoursNotice';
import LeaveButton from '~/pages/customer/components/leaveButton';
import MyProfile from '~/pages/customer/components/myProfile';
import { ISSUE_MAX } from '~/pages/customer/constants';
import { useHistory } from '~/pages/customer/hooks/useHistory';
import { useChat } from '~/services/chatContext';
import { getViewedDepartment, selectCustomer } from '~/store/slices/customerSlice';

const EMPTY = { id: 'new', messages: [] }; // chưa có phiên, chỉ có tin cũ ở trên

/** Khung chat trống của phòng chưa có cuộc nào. Tin đầu tiên khách gõ chính là vấn đề, gửi xong là vào hàng đợi. */
export default function NewChat() {
  const customer = useSelector(selectCustomer);
  const { account, connected, departments, drafts, joining, joiningText, joinError, notice } = customer;
  const chat = useChat();
  const department = getViewedDepartment(customer);
  const selected = departments.find((item) => item.id === department);
  const past = useHistory(department);
  const [searching, setSearching] = useState(false);
  const draft = drafts[department] ?? '';
  const pending = joining ? [{ cid: 'join', text: joiningText }] : [];

  const choose = (item) => {
    if (!joining) chat.chooseDepartment(item.id);
  };
  const change = (text) => {
    if (!joining) chat.setDraft(department, text);
  };
  const send = (text) => {
    if (!joining && selected) chat.join({ issue: text.trim(), department });
  };
  /** Chưa có phiên: vào hàng đợi trước, phiên tạo xong thì file tự được gửi. */
  const attach = (file) => {
    if (!joining && selected) chat.joinWithFile(department, file, draft);
  };

  const composer = { value: joining ? '' : draft, label: 'Nhập vấn đề cần hỗ trợ', maxLength: ISSUE_MAX, onChange: change, onSend: send, onAttach: attach };

  return (
    <ChatLayout>
      <aside className="hidden w-column shrink-0 overflow-y-auto border-r border-line p-5 md:block">
        <h2 className="mb-3 text-card-title">Phòng ban</h2>
        <DepartmentList value={department} onSelect={choose} />
      </aside>
      <ChatPane title={`Chào ${account.name}, bạn cần hỗ trợ gì?`} subtitle={selected && `Phòng ${selected.name}`} actions={<><SearchButton searching={searching} onToggle={() => setSearching(!searching)} /><MyProfile /><LeaveButton /></>}>
        <Notice connected={connected} text={joinError || notice} />
        <HoursNotice />
        <DepartmentList value={department} onSelect={choose} className="grid-cols-2 border-b border-line p-3 md:hidden" />
        <ChatBody key={department} session={EMPTY} mine="customer" past={past} pending={pending} note="Nhắn vấn đề của bạn, gửi xong là vào hàng đợi." composer={composer} searching={searching} onSearchEnd={() => setSearching(false)} />
      </ChatPane>
    </ChatLayout>
  );
}
