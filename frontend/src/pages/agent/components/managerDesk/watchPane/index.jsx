import { ArrowLeftIcon } from '@heroicons/react/24/outline';
import { useState } from 'react';

import ChatBody from '~/components/common/chatBody';
import ConfirmDialog from '~/components/common/confirmDialog';
import Notice from '~/components/common/notice';
import SearchButton from '~/components/common/searchButton';
import { Button } from '~/components/ui/button';
import { ChatPane } from '~/layouts/chatLayout';
import TransferMenu from '~/pages/agent/components/agentChatPane/transferMenu';
import BlockButton from '~/pages/agent/components/managerDesk/blockButton';
import { getWatchSubtitle } from '~/pages/agent/helpers';
import { useCustomerHistory } from '~/pages/agent/hooks';
import { useChat } from '~/services/chatContext';

/**
 * Quản lý đọc một cuộc chat. Hai chế độ:
 *  - Chưa tiếp quản: ô nhập chỉ để nhắn riêng cho nhân viên (tin nội bộ, khách không thấy); có nút Tiếp quản.
 *  - Đã tiếp quản (session.agent là mình): nhắn, gửi ảnh, kết thúc như một nhân viên.
 * chat = dòng tương ứng trong danh sách đang diễn ra; không còn dòng đó nghĩa là cuộc chat đã kết thúc hoặc về hàng đợi.
 * desk = {me, agents, departments, outbox, uploads, drafts, connected, notice} lấy từ store.
 */
export default function WatchPane({ session, chat: row, desk, onAssign, onClose }) {
  const chat = useChat();
  const [searching, setSearching] = useState(false);
  const [whisperDraft, setWhisperDraft] = useState('');
  const [ask, setAsk] = useState(null);
  const past = useCustomerHistory(session.id, !row);
  const { me, agents, departments, outbox, uploads, drafts, connected, notice } = desk;
  const { id, customerName } = session;
  const live = Boolean(row) && !session.closed;
  const mine = live && session.agent === me.username;

  const askTakeOver = () =>
    setAsk({
      title: `Tiếp quản cuộc chat với ${customerName}?`,
      body: `${row.agentName} sẽ rời cuộc chat. Bạn trả lời khách từ giờ, khách thấy bạn đã tiếp nhận.`,
      action: 'Tiếp quản',
      onOk: () => chat.takeOver(id),
    });
  const askEnd = () =>
    setAsk({ title: `Kết thúc phiên với ${customerName}?`, body: 'Khách sẽ được mời đánh giá.', action: 'Kết thúc', onOk: () => chat.end(id) });

  // Gỡ là xóa hẳn nội dung (cả ảnh), không hoàn tác được, nên hỏi lại
  const askRemove = (sessionId, messageId) =>
    setAsk({
      title: 'Gỡ tin nhắn này?',
      body: 'Nội dung bị xóa hẳn, hai bên chỉ còn thấy "Tin nhắn đã bị quản lý gỡ". Không hoàn tác được.',
      action: 'Gỡ tin',
      onOk: () => chat.removeMessage(sessionId, messageId),
    });

  const ownComposer = {
    value: drafts[id] ?? '',
    label: `Nhắn cho ${customerName}`,
    onChange: (text) => chat.setDraft(id, text),
    onSend: (text, replyTo) => chat.send(id, text, replyTo),
    onAttach: (file) => chat.sendFile(id, file),
  };
  const whisperComposer = {
    value: whisperDraft,
    label: 'Nhắn riêng cho nhân viên (khách không thấy)',
    onChange: setWhisperDraft,
    onSend: (text) => {
      chat.whisper(id, text);
      setWhisperDraft('');
    },
  };
  let composer = null; // cuộc đã kết thúc thì chỉ đọc
  if (mine) {
    composer = ownComposer;
  } else if (live) {
    composer = whisperComposer;
  }

  const leading = (
    <Button variant="ghost" size="icon" aria-label="Về danh sách" className="md:hidden" onClick={onClose}>
      <ArrowLeftIcon className="size-5" aria-hidden="true" />
    </Button>
  );

  const actions = (
    <>
      <SearchButton searching={searching} onToggle={() => setSearching(!searching)} />
      {live && !mine && <Button variant="outline" className="px-4" onClick={askTakeOver}>Tiếp quản</Button>}
      {live && (
        <TransferMenu
          label="Giao cho"
          colleagues={agents.filter((agent) => agent.username !== row.agent && !agent.disabled)}
          departments={departments}
          onAgent={(username) => onAssign(id, username)}
        />
      )}
      {mine && <Button variant="outline" className="px-4" onClick={askEnd}>Kết thúc</Button>}
      {session.customer && <BlockButton username={session.customer} name={customerName} />}
      <Button variant="outline" className="hidden px-4 md:inline-flex" onClick={onClose}>Đóng</Button>
    </>
  );

  return (
    <ChatPane title={customerName} subtitle={getWatchSubtitle(row, mine)} leading={leading} actions={actions}>
      <Notice connected={connected} text={notice} />
      <ChatBody
        session={session}
        mine="agent"
        past={past}
        pending={mine ? outbox.filter((item) => item.sid === id) : []}
        uploads={mine ? uploads.filter((item) => item.sid === id) : []}
        typingName={mine && session.typing ? customerName : null}
        seenUpTo={session.seenByCustomer}
        composer={composer}
        messageActions={mine}
        onRemove={askRemove}
        searching={searching}
        onSearchEnd={() => setSearching(false)}
      >
        {!mine && live && <p className="border-t border-line px-5 pt-3 text-center text-label text-fg-muted">Khách không thấy bạn ở đây. Tin bạn nhắn ở dưới chỉ nhân viên đọc được.</p>}
      </ChatBody>
      <ConfirmDialog ask={ask} onClose={() => setAsk(null)} />
    </ChatPane>
  );
}
