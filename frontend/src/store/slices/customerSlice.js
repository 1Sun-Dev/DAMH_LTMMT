import { createSlice } from '@reduxjs/toolkit';

import { replaceMessage } from '~/store/slices/replaceMessage';
import { removeUpload, uploadReducers } from '~/store/slices/uploadReducers';

export const initialState = {
  view: 'loading', // loading | auth | ready
  connected: false,
  account: null, // {username, name, phone, email, avatar}
  profileMessage: null, // câu báo trong hộp profile: {tone: ok | error | info, text}
  authReason: '', // vì sao phải đăng nhập lại, trang /login hiện câu này
  departments: [], // [{id, name, online, waiting}], rỗng nếu server chưa chia phòng
  hours: { open: true, text: '' }, // có đang trong giờ làm việc không, và giờ làm là mấy giờ
  department: '', // mã phòng khách vừa bấm, rỗng = chưa bấm. Đọc qua getViewedDepartment
  sessions: [], // mỗi phòng nhiều nhất một cuộc đang mở: [{id, status, department, position, agentName, agentOnline, messages, endReason, canRate, unread, typing}]
  history: { department: '', sessions: [] }, // cuộc chat cũ của một phòng: [{id, createdAt, messages}]
  drafts: {}, // chữ đang gõ dở, riêng cho từng phòng -> không gửi nhầm phòng
  outbox: [], // tin chưa được server xác nhận: [{sid, cid, text}]
  uploads: [], // ảnh, video đang gửi (xem uploadReducers.js)
  joining: false,
  joiningText: '', // vấn đề vừa gửi, hiện tạm trong lúc chờ server tạo phiên
  joinError: '',
  notice: '',
};

/** Phòng đang hiện trên màn: phòng khách bấm, không thì phòng của cuộc chat mở gần nhất, không nữa thì phòng đầu tiên. */
export function getViewedDepartment({ department, departments, sessions }) {
  const exists = !departments.length || departments.some((item) => item.id === department);
  if (department && exists) return department;
  return sessions[0]?.department ?? departments[0]?.id ?? '';
}

/** Cuộc chat của phòng đang xem, hoặc undefined nếu phòng đó chưa có cuộc nào. */
export function getViewedSession(state) {
  const department = getViewedDepartment(state);
  return state.sessions.find((session) => session.department === department);
}

const findSession = (state, sid) => state.sessions.find((session) => session.id === sid);
const countAgentMessages = (messages) => messages.filter((message) => message.from === 'agent').length;

/** Trạng thái màn khách. Chỉ đổi dữ liệu, không gửi mạng, không đụng localStorage; token không nằm ở đây. */
const customerSlice = createSlice({
  name: 'customer',
  initialState,
  reducers: {
    ...uploadReducers,
    /** Server gửi lại profile vừa lưu. */
    profileSaved(state, { payload }) {
      state.account = { ...state.account, ...payload };
    },
    profileMessageChanged(state, { payload }) {
      state.profileMessage = payload;
    },
    connected(state) {
      state.connected = true;
    },
    disconnected(state) {
      state.connected = false;
      state.sessions.forEach((session) => { session.typing = false; });
    },
    /** Chưa đăng nhập hoặc hết hạn: xoá sạch dữ liệu của người trước. payload là câu báo, có thể rỗng. */
    authShown(state, { payload = '' }) {
      return { ...initialState, view: 'auth', connected: state.connected, departments: state.departments, authReason: payload };
    },
    /** openIds: các cuộc server còn mở. Cuộc nào bị đóng trong lúc mất mạng thì bỏ, khách xem lại ở phần tin cũ. */
    signedIn(state, { payload: { account, openIds, hasSession } }) {
      state.account = account;
      state.sessions = state.sessions.filter((session) => session.status === 'ended' || openIds.includes(session.id));
      state.outbox = state.outbox.filter((item) => openIds.includes(item.sid));
      if (!hasSession) state.view = 'ready'; // có cuộc chat thì đợi nó về rồi mới vẽ, khỏi nháy khung trống
    },
    departmentChosen(state, { payload }) {
      const viewed = getViewedDepartment(state);
      if (payload === viewed) return;
      // Cuộc đã kết thúc mà khách xem xong rồi đi: lần sau quay lại là khung mới, có tin cũ ở trên
      state.sessions = state.sessions.filter((session) => session.status !== 'ended' || session.department !== viewed);
      state.department = payload;
      state.joinError = '';
      const session = getViewedSession(state);
      if (session) session.unread = 0;
    },
    departmentsLoaded(state, { payload: { items, hours } }) {
      state.departments = items;
      if (hours) state.hours = hours;
    },
    historyLoaded(state, { payload }) {
      state.history = payload;
    },
    /** payload = vấn đề vừa gửi, hiện tạm trong bong bóng "đang gửi" tới khi server tạo xong phiên. */
    joinStarted(state, { payload }) {
      Object.assign(state, { joining: true, joinError: '', joiningText: payload ?? '' });
    },
    joinFailed(state, { payload }) {
      Object.assign(state, { joining: false, joinError: payload });
    },
    /** Vào hàng xong: chữ vừa gõ đã thành tin đầu tiên. */
    joined(state, { payload }) {
      state.joining = false;
      state.department = payload;
      state.drafts[payload] = '';
    },
    /** Server gửi trọn một cuộc chat: thay bản cũ cùng mã, và thay cuộc đã xong của phòng đó. */
    sessionLoaded(state, { payload }) {
      const old = findSession(state, payload.id);
      const missed = old ? countAgentMessages(payload.messages) - countAgentMessages(old.messages) : 0;
      const session = { ...payload, typing: false, unread: (old?.unread ?? 0) + missed };
      if (old) state.sessions[state.sessions.indexOf(old)] = session;
      else state.sessions = [...state.sessions.filter((item) => item.department !== session.department), session];
      state.view = 'ready';
      if (getViewedSession(state)?.id === session.id) getViewedSession(state).unread = 0;
      // Tin nào server đã có thì bỏ khỏi outbox
      const received = new Set(payload.messages.map((message) => message.cid));
      state.outbox = state.outbox.filter((item) => !received.has(item.cid));
    },
    sessionChanged(state, { payload: { sid, changes } }) {
      const session = findSession(state, sid);
      if (!session) return;
      const viewing = getViewedSession(state)?.id === sid;
      const moved = changes.department && changes.department !== session.department;
      Object.assign(session, changes);
      if (!moved) return;
      // Nhân viên chuyển sang phòng khác: thay cuộc đã xong ở phòng đó, và màn đi theo nếu khách đang xem
      state.sessions = state.sessions.filter((item) => item.id === sid || item.department !== changes.department);
      if (viewing) state.department = changes.department;
    },
    /** Đóng khung của cuộc đã kết thúc để mở cuộc mới ở cùng phòng. */
    sessionClosed(state, { payload }) {
      state.department = getViewedDepartment(state);
      state.sessions = state.sessions.filter((session) => session.id !== payload);
    },
    draftChanged(state, { payload: { department, text } }) {
      state.drafts[department] = text;
    },
    messageQueued(state, { payload }) {
      state.outbox.push(payload);
      state.drafts[getViewedDepartment(state)] = '';
    },
    messageReceived(state, { payload: { sid, message } }) {
      const session = findSession(state, sid);
      if (!session || session.messages.some((item) => item.id === message.id)) return;
      session.messages.push(message);
      if (message.cid) state.outbox = state.outbox.filter((item) => item.cid !== message.cid);
      if (message.cid) removeUpload(state, message.cid); // tin có file đã tới: bỏ bong bóng "đang gửi"
      if (message.from !== 'agent') return;
      session.typing = false;
      if (getViewedSession(state)?.id !== sid) session.unread += 1;
    },
    /** Tin cũ có thêm cảm xúc hoặc bị thu hồi. */
    messageChanged(state, { payload: { sid, message } }) {
      replaceMessage(findSession(state, sid), message);
    },
    noticeChanged(state, { payload }) {
      state.notice = payload;
    },
  },
});

export const customerActions = customerSlice.actions;
export const selectCustomer = (state) => state.customer;
export default customerSlice.reducer;
