import { createContext, useContext } from 'react';

/** Đưa các lệnh gửi mạng (send, end, transfer...) xuống component mà không phải truyền qua từng tầng props. */
export const ChatContext = createContext(null);

export const useChat = () => useContext(ChatContext);
