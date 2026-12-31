import { useState } from 'react';

import Composer from '~/components/common/composer';
import MessageList from '~/components/common/messageList';
import PinnedBar from '~/components/common/pinnedBar';
import ReplyBar from '~/components/common/replyBar';
import SearchBar from '~/components/common/searchBar';
import { useJump } from '~/hooks/useJump';
import { useChat } from '~/services/chatContext';
import { messageKey } from '~/utils/messages';

const findMessage = (session, id) => session.messages.find((message) => message.id === id && !message.recalled);

/**
 * Phần thân khung chat, dùng chung cho khách, nhân viên và quản lý: thanh tìm, tin ghim, danh sách tin, ô nhập.
 * composer = {value, label, onChange, onSend(text, replyTo), onAttach}; null là chỉ đọc, không thao tác được trên tin.
 * messageActions = false: có ô nhập nhưng không thả cảm xúc, trả lời, ghim (ô nhắn riêng của quản lý chưa tiếp quản).
 * onRemove(sessionId, messageId): có thì thêm việc gỡ tin (chỉ quản lý).
 * children nằm giữa danh sách tin và ô nhập (vd. bảng chấm sao). list = các thuộc tính riêng của MessageList.
 */
export default function ChatBody({ session, mine, past = [], pending = [], composer = null, messageActions = true, onRemove, searching, onSearchEnd, children, ...list }) {
  const chat = useChat();
  const [replyId, setReplyId] = useState(null);
  const { focused, jump } = useJump();
  const pinned = session.pinnedId ? findMessage(session, session.pinnedId) : null;
  const replying = composer && replyId ? findMessage(session, replyId) : null; // tin gốc bị thu hồi thì dải trả lời tự mất
  const chatActions = composer && messageActions && { react: chat.react, pin: chat.pin, recall: chat.recall, reply: setReplyId };
  const actions = onRemove ? { ...chatActions, remove: onRemove } : chatActions;

  const send = (text) => {
    composer.onSend(text, replying?.id);
    setReplyId(null);
  };

  return (
    <>
      {searching && <SearchBar sessions={[...past, session]} onJump={jump} onClose={onSearchEnd} />}
      {pinned && (
        <PinnedBar message={pinned} onJump={() => jump(messageKey(session.id, pinned.id))} onUnpin={composer && (() => chat.pin(session.id, 0))} />
      )}
      <MessageList session={session} mine={mine} past={past} pending={pending} actions={actions} focused={focused} onJump={jump} {...list} />
      {children}
      {replying && <ReplyBar message={replying} onCancel={() => setReplyId(null)} />}
      {composer && <Composer {...composer} onSend={send} focusKey={replying?.id} />}
    </>
  );
}
