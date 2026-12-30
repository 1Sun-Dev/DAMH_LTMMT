import { useSelector } from 'react-redux';

import Notice from '~/components/common/notice';
import PasswordForm from '~/components/common/profileDialog/passwordForm';
import { Button } from '~/components/ui/button';
import EntryLayout from '~/layouts/entryLayout';
import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';

/** Quản lý vừa đặt lại mật khẩu: phải đổi sang mật khẩu của riêng mình rồi mới vào bàn làm việc. Server cũng chặn, không chỉ màn này. */
export default function PasswordGate() {
  const { me, connected, notice, profileMessage } = useSelector(selectAgent);
  const chat = useChat();
  return (
    <EntryLayout title="Đổi mật khẩu để tiếp tục" description={`Chào ${me.name}, quản lý vừa đặt mật khẩu tạm cho bạn. Mật khẩu hiện tại chính là mật khẩu tạm đó.`}>
      <Notice connected={connected} text={notice} />
      {profileMessage && <p role="alert" className="text-ui text-danger">{profileMessage.text}</p>}
      <PasswordForm />
      <Button variant="ghost" className="mt-4" onClick={chat.logout}>Đăng xuất</Button>
    </EntryLayout>
  );
}
