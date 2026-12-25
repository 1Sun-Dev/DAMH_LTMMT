import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import { getPastSessions } from '~/pages/customer/helpers';
import { useChat } from '~/services/chatContext';
import { selectCustomer } from '~/store/slices/customerSlice';

/** Các cuộc chat cũ của khách ở một phòng. Đổi phòng, có mạng lại hoặc mở phiên mới thì hỏi lại server. */
export function useHistory(department, currentId) {
  const { history, connected } = useSelector(selectCustomer);
  const chat = useChat();

  useEffect(() => {
    if (connected && department) chat.loadHistory(department);
  }, [chat, connected, department, currentId]);

  return getPastSessions(history, department, currentId);
}
