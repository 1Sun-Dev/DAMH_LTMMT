import { useState } from 'react';
import { ArrowRightStartOnRectangleIcon } from '@heroicons/react/24/outline';
import { useSelector } from 'react-redux';

import ConfirmDialog from '~/components/common/confirmDialog';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';
import { selectCustomer } from '~/store/slices/customerSlice';

/** Thoát tài khoản. Còn cuộc chat đang mở ở phòng nào đó thì hỏi lại, vì thoát là đóng hết. */
export default function LeaveButton() {
  const { account, sessions } = useSelector(selectCustomer);
  const chat = useChat();
  const [ask, setAsk] = useState(null);
  const chatting = sessions.some((session) => session.status !== 'ended');

  const askLeave = () =>
    setAsk({
      title: 'Thoát tài khoản?',
      body: 'Mọi cuộc chat đang mở sẽ kết thúc, muốn chat lại thì phải đăng nhập. Nên dùng khi bạn ngồi máy chung.',
      action: 'Thoát',
      onOk: chat.leave,
    });

  return (
    <>
      <Button variant="ghost" size="icon" aria-label={`Thoát tài khoản ${account.username}`} title="Thoát" onClick={chatting ? askLeave : chat.leave}>
        <ArrowRightStartOnRectangleIcon className="size-5" aria-hidden="true" />
      </Button>
      <ConfirmDialog ask={ask} onClose={() => setAsk(null)} />
    </>
  );
}
