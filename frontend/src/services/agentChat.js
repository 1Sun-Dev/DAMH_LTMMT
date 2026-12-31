import { ChatSocket } from '~/services/chatSocket';
import { makeManagerClient } from '~/services/managerClient';
import { makeMessageClient } from '~/services/messageClient';
import { makeNotifier } from '~/services/noticeTimer';
import { makeProfileClient } from '~/services/profileClient';
import { makeResender, newCid } from '~/services/outbox';
import { makeSeenReporter } from '~/services/seenReporter';
import { makeTypingNotifier } from '~/services/typingNotifier';
import { makeUploader } from '~/services/uploader';
import { agentActions as actions, selectAgent } from '~/store/slices/agentSlice';
import { AGENT_OUTBOX, AGENT_TOKEN } from '~/utils/storageKeys';

/** Màn rộng thì tự mở khách mới; điện thoại thì không, vì sẽ che mất danh sách. 768px = mốc md của Tailwind. */
const canAutoOpen = () => matchMedia('(min-width: 768px)').matches;

/**
 * Nối server với store màn nhân viên.
 * Token nằm trong sessionStorage: rớt mạng thì tự vào lại, đóng tab thì mất.
 */
export function createAgentChat(store) {
  const { dispatch } = store;
  const getState = () => selectAgent(store.getState());
  let token = sessionStorage.getItem(AGENT_TOKEN);
  let creating = null; // tên đăng nhập đang chờ server tạo
  let picking = null; // khách đang chờ mà nhân viên vừa bấm chọn
  let monitoring = false; // quản lý đang mở mục Mạng
  const typingTimers = new Map();

  const unsubscribe = store.subscribe(() => {
    sessionStorage.setItem(AGENT_OUTBOX, JSON.stringify(getState().outbox));
    seen.report();
  });

  const socket = new ChatSocket({
    open() {
      dispatch(actions.connected());
      if (token) socket.send({ type: 'resume', token });
      else if (getState().view !== 'login') dispatch(actions.loginShown());
    },
    close() {
      seen.pause();
      dispatch(actions.disconnected());
    },
    message: (message) => handlers[message.type]?.(message),
  });

  const isOpenSession = (sid) => getState().sessions.some((session) => session.id === sid && !session.closed);
  const sendMessage = (item) => socket.send({ type: 'msg', sessionId: item.sid, text: item.text, cid: item.cid, replyTo: item.replyTo });
  const resender = makeResender(() => getState().outbox.filter((item) => isOpenSession(item.sid)), sendMessage);
  const typing = makeTypingNotifier((on) => {
    const { current } = getState();
    if (isOpenSession(current)) socket.send({ type: 'typing', sessionId: current, typing: on });
  });
  const getOpenSession = () => {
    const { sessions, current, watched, me } = getState();
    // Quản lý đã tiếp quản cuộc đang xem: đọc tin ở đó cũng phải báo "Đã xem" cho khách
    if (watched && !watched.closed && watched.agent === me?.username) return watched;
    return sessions.find((session) => session.id === current && !session.closed);
  };
  const seen = makeSeenReporter(getOpenSession, 'agent', (sessionId, upTo) => socket.send({ type: 'seen', sessionId, upTo }));
  const notify = makeNotifier((text) => dispatch(actions.noticeChanged(text)));
  const uploader = makeUploader({ dispatch, actions, getToken: () => token, notify });
  const messages = makeMessageClient({ socket, dispatch, actions, notify });
  const profile = makeProfileClient({
    socket,
    dispatch,
    actions,
    getToken: () => token,
    setToken(newToken) {
      token = newToken;
      sessionStorage.setItem(AGENT_TOKEN, newToken);
    },
  });
  const changeSession = (sid, changes) => dispatch(actions.sessionChanged({ sid, changes }));

  function forget() {
    token = null;
    sessionStorage.removeItem(AGENT_TOKEN);
  }

  function showTyping(sid, on) {
    clearTimeout(typingTimers.get(sid));
    changeSession(sid, { typing: on });
    if (on) typingTimers.set(sid, setTimeout(() => changeSession(sid, { typing: false }), 5000));
  }

  /** Lệnh không nằm trong outbox: mất mạng thì báo ngay thay vì im lặng. */
  function command(message) {
    if (!socket.send(message)) notify('Đang mất kết nối, thao tác chưa thực hiện được.');
  }

  const manager = makeManagerClient({ dispatch, command, notify });

  function select(sid) {
    typing.stop(); // tắt "đang gõ" ở khách cũ trước khi chuyển sang khách mới
    dispatch(actions.sessionSelected(sid));
  }

  const handlers = {
    login_ok(message) {
      token = message.token;
      sessionStorage.setItem(AGENT_TOKEN, token);
      seen.resume();
      const { username, name, role, department, phone, email, avatar, mustChangePassword, departments, maxSessions, sessions } = message;
      const me = { username, name, role, department, phone, email, avatar, mustChangePassword };
      dispatch(actions.loggedIn({ me, departments, maxSessions, sessions, autoOpen: canAutoOpen() }));
      resender.flush();
      // Server quên những gì quản lý đang xem mỗi khi nối lại, nên phải xin xem lại
      const { watched } = getState();
      if (watched) socket.send({ type: 'chat_watch', sessionId: watched.id });
      if (monitoring) socket.send({ type: 'monitor_start' });
    },
    resume_failed() {
      forget();
      dispatch(actions.loginShown('Phiên đăng nhập đã hết hoặc được mở ở nơi khác. Hãy đăng nhập lại.'));
    },
    logged_out(message) {
      forget();
      dispatch(actions.loginShown(message.message)); // có thể kèm lý do, vd. tài khoản bị khóa
    },
    session_start({ session, note }) {
      dispatch(actions.sessionStarted({ session, note, autoOpen: canAutoOpen() }));
      if (session.id !== picking) return; // khách máy tự giao thì không cướp khung chat đang mở
      picking = null;
      select(session.id);
    },
    message: (message) => dispatch(actions.messageReceived({ sid: message.sessionId, message: message.message })),
    typing: (message) => showTyping(message.sessionId, message.typing),
    seen: (message) => changeSession(message.sessionId, { seenByCustomer: message.upTo }),
    /** Khách đổi tên, ảnh, số điện thoại, email. */
    customer_profile: ({ type: _type, sessionId, ...changes }) => changeSession(sessionId, changes),
    presence: (message) => changeSession(message.sessionId, { customerOnline: message.online }),
    session_ended: (message) => changeSession(message.sessionId, { closed: `Phiên đã kết thúc bởi ${message.by}`, typing: false }),
    session_removed: (message) => changeSession(message.sessionId, { closed: message.reason, typing: false }),
    queue: (message) => dispatch(actions.queueLoaded(message.items)),
    agents: (message) => dispatch(actions.agentsLoaded(message.agents)),
    notes: (message) => dispatch(actions.notesLoaded(message.items)),
    announcements: (message) => dispatch(actions.announcementsLoaded(message.items)),
    /** Khách nhắn mà mình chưa trả lời quá lâu. */
    reply_reminder({ sessionId, customerName, minutes }) {
      changeSession(sessionId, { overdue: true });
      notify(`${customerName} đang chờ bạn trả lời (${minutes} phút).`);
    },
    departments: (message) => dispatch(actions.departmentsLoaded(message.items)),
    templates: (message) => dispatch(actions.templatesLoaded(message.items)),
    active_chats: (message) => dispatch(actions.activeChatsLoaded(message.items)),
    chat_view: (message) => dispatch(actions.chatWatched(message.session)),
    monitor(message) {
      if (monitoring) dispatch(actions.networkLoaded(message));
    },
    customer_history: ({ sessionId, sessions }) => dispatch(actions.customerHistoryLoaded({ sid: sessionId, sessions })),
    agent_saved({ username }) {
      if (username !== creating) return;
      creating = null;
      dispatch(actions.agentCreated(username));
      notify(`Đã thêm nhân viên ${username}.`);
    },
    rate_limited(message) {
      notify(message.message);
      resender.later();
    },
    ...profile.handlers,
    password_changed(message) {
      profile.handlers.password_changed(message);
      dispatch(actions.passwordChanged());
    },
    ...manager.handlers,
    ...messages.handlers,
    error(message) {
      if (profile.handleError(message.message)) return; // lỗi của hộp profile thì hiện trong hộp đó
      picking = null; // khách đã có người khác nhận, hoặc vừa rời đi
      notify(message.message);
    },
  };

  return {
    /** Ai đang xem: để tải ảnh, video bằng đúng token của màn này (quản lý cũng dùng token này). */
    viewer: 'agent',
    ...messages.commands,
    ...manager.commands,
    saveProfile: profile.save,
    changePassword: profile.changePassword,
    uploadAvatar: profile.uploadAvatar,
    removeAvatar: profile.removeAvatar,
    clearProfileMessage: profile.clearMessage,
    start: () => socket.start(),
    /** Rời trang: ngừng gửi lại, ngừng ghi outbox. Token vẫn giữ nên quay lại là vào đúng phiên. */
    stop() {
      typing.stop();
      seen.stop();
      resender.stop();
      unsubscribe();
      socket.stop();
    },
    logout: () => command({ type: 'logout' }),
    select,
    /** Chọn một khách đang chờ. Server giao xong (session_start) thì mới mở khung chat. */
    pickWaiting(sid) {
      picking = sid;
      command({ type: 'queue_pick', sessionId: sid });
    },
    setDraft(sid, text) {
      dispatch(actions.draftChanged({ sid, text }));
      typing.poke();
    },
    /** replyTo = mã tin đang trả lời, không có thì là tin thường. */
    send(sid, text, replyTo) {
      const item = { sid, cid: newCid(), text, replyTo };
      dispatch(actions.messageQueued(item));
      sendMessage(item);
      typing.stop();
    },
    /** Gửi ảnh/video cho khách của phiên sid. */
    sendFile: (sid, file) => uploader.send(sid, file),
    retryUpload: (cid) => uploader.retry(cid),
    dismissUpload: (cid) => uploader.dismiss(cid),
    end: (sid) => command({ type: 'end_session', sessionId: sid }),
    transfer: (sid, to) => command({ type: 'transfer', sessionId: sid, to }),
    transferToDepartment: (sid, toDepartment) => command({ type: 'transfer', sessionId: sid, toDepartment }),
    setPaused: (paused) => command({ type: 'set_paused', paused }),
    finishNote: (noteId) => command({ type: 'note_done', noteId }),
    createAgent(agent) {
      creating = agent.username;
      command({ type: 'agent_create', ...agent });
    },
    setAgentDisabled: (username, disabled) => command({ type: 'agent_set_disabled', username, disabled }),
    setAgentMax: (username, max) => command({ type: 'agent_set_max', username, max }),
    /** Các cuộc chat khác của khách ở phiên sid. Mất mạng thì thôi, có mạng lại màn sẽ tự hỏi. */
    loadCustomerHistory: (sid) => socket.send({ type: 'customer_history', sessionId: sid }),
    watchChat: (sid) => command({ type: 'chat_watch', sessionId: sid }),
    stopWatching() {
      dispatch(actions.chatWatched(null));
      socket.send({ type: 'chat_unwatch' });
    },
    startMonitor() {
      monitoring = true;
      socket.send({ type: 'monitor_start' }); // đang mất mạng thì login_ok sẽ gửi
    },
    stopMonitor() {
      monitoring = false;
      dispatch(actions.networkLoaded(null));
      socket.send({ type: 'monitor_stop' });
    },
    assignChat: (sid, to) => command({ type: 'chat_assign', sessionId: sid, to }),
    readAnnouncement: (id) => command({ type: 'announcement_read', id }),
    /** Quản lý gỡ tin vi phạm; server gửi message_changed cho mọi người đang xem. */
    removeMessage: (sid, messageId) => command({ type: 'message_remove', sessionId: sid, messageId }),
    /** Nhắn riêng cho nhân viên đang phụ trách, khách không thấy. */
    whisper: (sid, text) => command({ type: 'chat_whisper', sessionId: sid, text, cid: newCid() }),
    /** Quản lý nhận khách về mình; server gửi lại chat_view có agent là mình. */
    takeOver: (sid) => command({ type: 'chat_take_over', sessionId: sid }),
    closeSession: (sid) => dispatch(actions.sessionClosed(sid)),
  };
}
