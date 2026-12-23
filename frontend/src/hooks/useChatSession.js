import { useEffect, useState } from 'react';

/** Tạo store + kết nối khi vào trang chat, ngắt sạch khi rời trang. */
export function useChatSession(createStore, createChat) {
  const [session] = useState(() => {
    const store = createStore();
    return { store, chat: createChat(store) };
  });

  useEffect(() => {
    session.chat.start();
    return session.chat.stop;
  }, [session]);

  return session;
}
