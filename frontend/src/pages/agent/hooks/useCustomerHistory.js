import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';

const NONE = [];

/** Các cuộc chat khác của khách này, ở mọi phòng. Mở khách nào thì hỏi server khách đó; có mạng lại thì hỏi lại. */
export function useCustomerHistory(sessionId, closed = false) {
  const { histories, connected } = useSelector(selectAgent);
  const chat = useChat();

  useEffect(() => {
    if (connected && !closed) chat.loadCustomerHistory(sessionId); // đóng rồi thì server không cho xem nữa
  }, [chat, connected, sessionId, closed]);

  return histories[sessionId] ?? NONE;
}
