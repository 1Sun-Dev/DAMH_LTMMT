import { ChatSocket } from '~/services/chatSocket';
import { makeMessageClient } from '~/services/messageClient';
import { makeNotifier } from '~/services/noticeTimer';
import { makeProfileClient } from '~/services/profileClient';
import { makeResender, newCid } from '~/services/outbox';
import { makeSeenReporter } from '~/services/seenReporter';
import { makeTypingNotifier } from '~/services/typingNotifier';
import { makeUploader } from '~/services/uploader';
import { customerActions as actions, getViewedSession, selectCustomer } from '~/store/slices/customerSlice';
import { attachmentLabel, checkMediaFile } from '~/utils/mediaRules';
import { CUSTOMER_OPEN_CHAT, CUSTOMER_OUTBOX, CUSTOMER_TOKEN } from '~/utils/storageKeys';

/** Tình hình các phòng (ai trực, mấy người chờ) đổi liên tục nên hỏi lại đều. */
const DEPARTMENTS_EVERY = 10000;

const isOpen = (session) => session.status !== 'ended';

/**
 * Nối server với store màn khách: nhận tin thì dispatch, người dùng bấm thì gửi lệnh.
 * Khách mở được mỗi phòng một cuộc chat, nên lệnh nào cũng kèm mã cuộc đang xem.
 * Token nằm trong localStorage nên tải lại trang hay rớt mạng vẫn vào lại đúng phiên.
 */
export function createCustomerChat(store) {
  const { dispatch } = store;
  const getState = () => selectCustomer(store.getState());
  let token = localStorage.getItem(CUSTOMER_TOKEN);
  let pendingJoin = null;
  let waitingFile = null; // { department, file }: file chọn ở màn nhập vấn đề, gửi ngay khi phiên được tạo
  let departmentsTimer = null;
  const typingTimers = new Map();

  const unsubscribe = store.subscribe(() => {
    const { view, sessions, outbox } = getState();
    localStorage.setItem(CUSTOMER_OUTBOX, JSON.stringify(outbox));
    seen.report();
    if (view === 'loading') return; // chưa biết server còn giữ cuộc chat hay không
    if (sessions.some(isOpen)) localStorage.setItem(CUSTOMER_OPEN_CHAT, '1');
    else localStorage.removeItem(CUSTOMER_OPEN_CHAT);
  });

  const socket = new ChatSocket({
    open() {
      dispatch(actions.connected());
      if (token) socket.send({ type: 'resume', token });
      else if (getState().view !== 'auth') dispatch(actions.authShown());
    },
    close() {
      seen.pause();
      dispatch(actions.disconnected());
    },
    message: (message) => handlers[message.type]?.(message),
  });

  const sendMessage = (item) => socket.send({ type: 'msg', sessionId: item.sid, text: item.text, cid: item.cid, replyTo: item.replyTo });
  const resender = makeResender(() => {
    const { sessions, outbox } = getState();
    return outbox.filter((item) => sessions.some((session) => session.id === item.sid && isOpen(session)));
  }, sendMessage);
  const getCurrent = () => getViewedSession(getState());
  const getOpenSession = () => {
    const session = getCurrent();
    return session && isOpen(session) ? session : null;
  };
  const seen = makeSeenReporter(getOpenSession, 'customer', (sessionId, upTo) => socket.send({ type: 'seen', sessionId, upTo }));
  const typing = makeTypingNotifier((on) => {
    const session = getCurrent();
    if (session?.status === 'active') socket.send({ type: 'typing', sessionId: session.id, typing: on });
  });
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
      localStorage.setItem(CUSTOMER_TOKEN, newToken);
    },
  });
  const changeSession = (sid, changes) => dispatch(actions.sessionChanged({ sid, changes }));

  const askDepartments = () => socket.send({ type: 'departments' });

  /** Lệnh cho cuộc đang xem. Không nằm trong outbox nên mất mạng thì báo ngay thay vì im lặng. */
  function command(message, failed) {
    if (!socket.send({ ...message, sessionId: getCurrent()?.id })) notify(`Đang mất kết nối, ${failed}`);
  }

  function load(session) {
    dispatch(actions.sessionLoaded(session));
    resender.flush();
  }

  /** Phiên vừa tạo xong: nếu khách đã chọn file lúc còn ở màn nhập vấn đề thì gửi luôn vào phiên này. */
  function sendWaitingFile(session) {
    if (!waitingFile || waitingFile.department !== session.department) return;
    const { file } = waitingFile;
    waitingFile = null;
    uploader.send(session.id, file);
  }

  function join(form) {
    pendingJoin = { type: 'customer_join', ...form };
    dispatch(actions.joinStarted(form.issue));
    socket.send(pendingJoin); // đang mất mạng thì open() sẽ gửi
  }

  function finishJoin(department = pendingJoin.department) {
    pendingJoin = null;
    dispatch(actions.joined(department));
  }

  function forget(reason) {
    token = null;
    pendingJoin = null;
    localStorage.removeItem(CUSTOMER_TOKEN);
    dispatch(actions.authShown(reason));
  }

  function showTyping(sid, on) {
    clearTimeout(typingTimers.get(sid));
    changeSession(sid, { typing: on });
    if (on) typingTimers.set(sid, setTimeout(() => changeSession(sid, { typing: false }), 5000));
  }

  const handlers = {
    departments: (message) => dispatch(actions.departmentsLoaded({ items: message.items, hours: message.hours })),
    history: ({ department, sessions }) => dispatch(actions.historyLoaded({ department, sessions })),
    /** Token đúng, đã vào. hasSession = true thì server gửi tiếp mỗi cuộc chat một tin "state". */
    customer_ok(message) {
      token = message.token;
      localStorage.setItem(CUSTOMER_TOKEN, token);
      seen.resume();
      const openIds = message.openSessions.map((session) => session.id);
      const { username, name, phone, email, avatar } = message;
      dispatch(actions.signedIn({ account: { username, name, phone, email, avatar }, openIds, hasSession: message.hasSession }));
      askDepartments();
      if (!pendingJoin) return;
      // Rớt mạng đúng lúc vào hàng: server đã nhận rồi thì thôi, chưa thì gửi lại
      const opened = message.openSessions.find((session) => session.department === pendingJoin.department);
      if (!opened) {
        socket.send(pendingJoin);
        return;
      }
      finishJoin();
      sendWaitingFile(opened);
    },
    joined({ session }) {
      load(session);
      sendWaitingFile(session);
      dispatch(actions.departmentChosen(session.department));
      finishJoin(session.department);
    },
    state({ session }) {
      // Nối lại mạng: server gửi cả cuộc gần nhất dù đã xong. Khách đã đóng khung đó rồi thì đừng mở lại
      const { view, sessions } = getState();
      const known = sessions.some((item) => item.id === session.id);
      if (session.status === 'ended' && view === 'ready' && !known) return;
      load(session);
    },
    left: () => forget(),
    /** Bị quản lý chặn. */
    logged_out: (message) => forget(message.message),
    resume_failed() {
      forget('Phiên đăng nhập đã hết hạn. Đăng nhập lại để chat tiếp.');
    },
    status: ({ type: _type, sessionId, ...changes }) => changeSession(sessionId, changes),
    message: (message) => dispatch(actions.messageReceived({ sid: message.sessionId, message: message.message })),
    typing: (message) => showTyping(message.sessionId, message.typing),
    seen: (message) => changeSession(message.sessionId, { seenByAgent: message.upTo }),
    presence: (message) => changeSession(message.sessionId, { agentOnline: message.online }),
    rated: (message) => changeSession(message.sessionId, { rating: message.stars }),
    rate_limited(message) {
      notify(message.message);
      resender.later();
    },
    ...profile.handlers,
    ...messages.handlers,
    error(message) {
      if (profile.handleError(message.message)) return; // lỗi của hộp profile thì hiện trong hộp đó
      if (!pendingJoin) {
        notify(message.message);
        return;
      }
      pendingJoin = null;
      waitingFile = null; // chưa vào được hàng thì cũng không gửi file
      dispatch(actions.joinFailed(message.message));
    },
  };

  return {
    /** Ai đang xem: để tải ảnh, video bằng đúng token của màn này. */
    viewer: 'customer',
    ...messages.commands,
    saveProfile: profile.save,
    changePassword: profile.changePassword,
    uploadAvatar: profile.uploadAvatar,
    removeAvatar: profile.removeAvatar,
    clearProfileMessage: profile.clearMessage,
    start() {
      socket.start();
      departmentsTimer = setInterval(() => {
        if (getState().account) askDepartments();
      }, DEPARTMENTS_EVERY);
    },
    /** Rời trang: ngừng gửi lại, ngừng ghi outbox. Token vẫn giữ nên quay lại là vào đúng phiên. */
    stop() {
      clearInterval(departmentsTimer);
      typing.stop();
      seen.stop();
      resender.stop();
      unsubscribe();
      socket.stop();
    },
    /** Cuộc cũ đã kết thúc: mở khung chat trống ở đúng phòng đó. */
    startNew: () => dispatch(actions.sessionClosed(getCurrent().id)),
    /** Chỉ đổi phòng đang xem. Cuộc chat ở phòng cũ vẫn mở, nhân viên vẫn nhắn được. */
    chooseDepartment(department) {
      typing.stop(); // tắt "đang gõ" ở phòng cũ trước khi sang phòng mới
      dispatch(actions.departmentChosen(department));
    },
    loadHistory: (department) => socket.send({ type: 'history', department }),
    setDraft(department, text) {
      dispatch(actions.draftChanged({ department, text }));
      if (getCurrent()?.status === 'active') typing.poke();
    },
    join,
    /**
     * Khách chọn ảnh/video ngay ở màn nhập vấn đề, lúc chưa có phiên: vào hàng đợi trước, phiên tạo xong thì tự gửi file.
     * Chữ đang gõ dở thì làm vấn đề; chưa gõ gì thì vấn đề là "📷 Ảnh" hoặc "🎬 Video".
     */
    joinWithFile(department, file, text) {
      const check = checkMediaFile(file);
      if (check.error) {
        notify(check.error);
        return;
      }
      waitingFile = { department, file };
      join({ issue: text.trim() || attachmentLabel(check.kind), department });
    },
    /** replyTo = mã tin đang trả lời, không có thì là tin thường. */
    send(text, replyTo) {
      const item = { sid: getCurrent().id, cid: newCid(), text, replyTo };
      dispatch(actions.messageQueued(item));
      sendMessage(item);
      typing.stop();
    },
    /** Gửi ảnh/video vào cuộc đang xem. */
    sendFile(file) {
      const session = getCurrent();
      if (session) uploader.send(session.id, file);
    },
    retryUpload: (cid) => uploader.retry(cid),
    dismissUpload: (cid) => uploader.dismiss(cid),
    end: () => command({ type: 'end_session' }, 'chưa kết thúc được.'),
    /** Server lưu lời nhắn rồi kết thúc phiên, màn tự đổi theo tin 'status'. */
    leaveNote: (note) => command({ type: 'leave_note', ...note }, 'chưa gửi được lời nhắn.'),
    rate: (stars, comment) => command({ type: 'rate', stars, comment }, 'chưa gửi được đánh giá.'),
    /** Server thu hồi token rồi trả 'left'. Mất mạng thì vẫn xoá phía máy này. */
    leave() {
      if (!socket.send({ type: 'leave' })) handlers.left();
    },
  };
}
