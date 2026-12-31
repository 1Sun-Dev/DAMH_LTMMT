import { createSlice } from '@reduxjs/toolkit';

import { replaceMessage } from '~/store/slices/replaceMessage';
import { removeUpload, uploadReducers } from '~/store/slices/uploadReducers';

export const initialState = {
  view: 'loading', // loading | login | desk
  connected: false,
  me: null, // {username, name, role: agent | manager, department, phone, email, avatar, mustChangePassword}
  profileMessage: null, // câu báo trong hộp profile: {tone: ok | error | info, text}
  departments: [], // [{id, name, hidden}], có cả phòng đã ẩn
  templates: [], // câu trả lời mẫu [{id, title, text}]
  maxSessions: 3,
  sessions: [], // [{id, customerName, issue, customerOnline, messages, unread, closed, note, typing}]
  current: null, // id phiên đang mở
  drafts: {}, // chữ đang gõ dở, riêng cho từng phiên -> không gửi nhầm khách
  outbox: [], // [{sid, cid, text}]
  uploads: [], // ảnh, video đang gửi (xem uploadReducers.js)
  queue: [],
  agents: [],
  histories: {}, // mã phiên -> các cuộc chat khác của khách đó [{id, createdAt, departmentName, open, messages}]
  notes: [], // lời nhắn chưa xử lý
  announcements: [], // thông báo quản lý gửi cho mình, mới trước: [{id, fromName, text, ts, read}]
  activeChats: [], // quản lý: mọi cuộc chat đang diễn ra [{sessionId, customer, name, issue, department, agent, agentName, agentOnline}]
  watched: null, // quản lý: cuộc chat đang mở xem, có đủ tin nhắn
  network: null, // quản lý: số liệu mạng mới nhất, chỉ có khi đang mở mục Mạng
  createdAgent: '', // nhân viên quản lý vừa thêm xong
  loginReason: '', // vì sao phải đăng nhập lại, trang /login hiện câu này
  notice: '',
};

const toSession = (data, note = null) => ({ ...data, note, unread: 0, closed: null, typing: false });

/** Số tin khách đã nhắn mà chưa ai trả lời, kể cả lúc còn đứng chờ. */
function countUnanswered(messages) {
  const chat = messages.filter((message) => message.from !== 'system');
  return chat.length - 1 - chat.findLastIndex((message) => message.from === 'agent');
}

/** Số tin khách nhắn mà nhân viên chưa xem, để tải lại trang vẫn còn số chưa đọc. */
const countUnseen = ({ messages, seenByAgent = 0 }) => messages.filter((message) => message.from === 'customer' && message.id > seenByAgent).length;

const findSession = (state, sid) => state.sessions.find((session) => session.id === sid);
/** Quản lý không có phiên nào, chỉ có cuộc đang mở xem. */
const findChat = (state, sid) => (state.watched?.id === sid ? state.watched : findSession(state, sid));

/** Trạng thái màn nhân viên. Chỉ đổi dữ liệu, không gửi mạng; token không nằm ở đây. */
const agentSlice = createSlice({
  name: 'agent',
  initialState,
  reducers: {
    ...uploadReducers,
    /** Server gửi lại profile vừa lưu. */
    profileSaved(state, { payload }) {
      state.me = { ...state.me, ...payload };
    },
    profileMessageChanged(state, { payload }) {
      state.profileMessage = payload;
    },
    departmentsLoaded(state, { payload }) {
      state.departments = payload;
    },
    templatesLoaded(state, { payload }) {
      state.templates = payload;
    },
    /** Đã đổi mật khẩu tạm: vào được bàn làm việc. */
    passwordChanged(state) {
      state.me.mustChangePassword = false;
    },
    connected(state) {
      state.connected = true;
    },
    disconnected(state) {
      state.connected = false;
    },
    loginShown(state, { payload = '' }) {
      return { ...initialState, connected: state.connected, outbox: state.outbox, view: 'login', loginReason: payload };
    },
    loggedIn(state, { payload }) {
      // Đồng bộ mọi phiên đang mở theo server; phiên đã đóng thì giữ để nhân viên còn xem lại
      const open = payload.sessions.map((session) => toSession(session));
      const openIds = new Set(open.map((session) => session.id));
      const received = new Set(open.flatMap((session) => session.messages.map((message) => message.cid)));
      const closed = state.sessions.filter((session) => session.closed && !openIds.has(session.id));
      Object.assign(state, { view: 'desk', me: payload.me, departments: payload.departments ?? [], maxSessions: payload.maxSessions });
      state.sessions = [...open, ...closed];
      state.outbox = state.outbox.filter((item) => openIds.has(item.sid) && !received.has(item.cid));
      if (!findSession(state, state.current)) state.current = (payload.autoOpen && open[0]?.id) || null;
      open.forEach((session) => { session.unread = session.id === state.current ? 0 : countUnseen(session); });
    },
    sessionStarted(state, { payload }) {
      const session = toSession(payload.session, payload.note);
      if (!state.current && payload.autoOpen) state.current = session.id;
      if (state.current !== session.id) session.unread = countUnanswered(session.messages);
      state.sessions = [session, ...state.sessions.filter((item) => item.id !== session.id)];
    },
    sessionChanged(state, { payload }) {
      const session = findChat(state, payload.sid);
      if (session) Object.assign(session, payload.changes);
    },
    messageReceived(state, { payload: { sid, message } }) {
      const session = findChat(state, sid);
      if (!session || session.messages.some((item) => item.id === message.id)) return; // đã có -> bỏ, chống trùng
      session.messages.push(message);
      if (message.from === 'customer') {
        session.typing = false;
        if (state.current !== sid) session.unread += 1;
      }
      if (message.from === 'agent') session.overdue = false; // đã trả lời khách thì hết bị nhắc
      if (message.cid) state.outbox = state.outbox.filter((item) => item.cid !== message.cid);
      if (message.cid) removeUpload(state, message.cid); // tin có file đã tới: bỏ bong bóng "đang gửi"
    },
    /** Tin cũ có thêm cảm xúc hoặc bị thu hồi. */
    messageChanged(state, { payload: { sid, message } }) {
      replaceMessage(findChat(state, sid), message);
    },
    customerHistoryLoaded(state, { payload: { sid, sessions } }) {
      state.histories[sid] = sessions;
      // Cuộc đã đóng mà nay nằm trong phần tin cũ thì bỏ dòng riêng của nó, để mỗi khách chỉ còn một dòng như Zalo
      const pastIds = new Set(sessions.map((session) => session.id));
      state.sessions = state.sessions.filter((session) => !session.closed || session.id === state.current || !pastIds.has(session.id));
    },
    messageQueued(state, { payload }) {
      state.outbox.push(payload);
      state.drafts[payload.sid] = '';
    },
    draftChanged(state, { payload }) {
      state.drafts[payload.sid] = payload.text;
    },
    sessionSelected(state, { payload }) {
      state.current = payload;
      const session = findSession(state, payload);
      if (session) session.unread = 0;
    },
    sessionClosed(state, { payload }) {
      state.sessions = state.sessions.filter((session) => session.id !== payload);
      state.outbox = state.outbox.filter((item) => item.sid !== payload);
      delete state.histories[payload];
      state.current = null;
    },
    queueLoaded(state, { payload }) {
      state.queue = payload;
    },
    agentsLoaded(state, { payload }) {
      state.agents = payload;
    },
    announcementsLoaded(state, { payload }) {
      state.announcements = payload;
    },
    notesLoaded(state, { payload }) {
      state.notes = payload;
    },
    activeChatsLoaded(state, { payload }) {
      state.activeChats = payload;
    },
    /** payload = null là thôi xem. */
    chatWatched(state, { payload }) {
      state.watched = payload;
    },
    /** payload = null là thôi xem. */
    networkLoaded(state, { payload }) {
      state.network = payload;
    },
    agentCreated(state, { payload }) {
      state.createdAgent = payload;
    },
    noticeChanged(state, { payload }) {
      state.notice = payload;
    },
  },
});

export const agentActions = agentSlice.actions;
export const selectAgent = (state) => state.agent;
export default agentSlice.reducer;
