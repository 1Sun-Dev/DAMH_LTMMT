import { createSlice } from '@reduxjs/toolkit';

import { agentActions } from '~/store/slices/agentSlice';

export const initialState = {
  results: null, // kết quả tra cứu: {total, items: [{id, customerName, agentName, departmentName, createdAt, rating, ...}]}
  record: null, // cuộc chat đã kết thúc đang mở đọc, có đủ tin nhắn
  report: null, // {from, to, total, days, departments, agents, comments}
  audit: null, // nhật ký thao tác, mới trước cũ sau: [{ts, username, name, text}]
  blocked: null, // khách đang bị chặn: [{username, name, reason, blockedAt}]
  hours: null, // giờ làm việc: {enabled, days: '1,2,3', open: '08:00', close}
  faqs: [], // câu hỏi thường gặp cho bot: [{id, keywords, answer}]
  sentAnnouncements: [], // thông báo đã gửi, mới trước: [{id, fromName, targetLabel, text, ts, total, readNames, unreadNames}]
  saved: {}, // loại form -> đã lưu mấy lần. Số đổi thì form dùng nó làm key sẽ tự trống lại
};

/** Dữ liệu chỉ quản lý mới có. Đăng xuất là xoá sạch. */
const managerSlice = createSlice({
  name: 'manager',
  initialState,
  reducers: {
    resultsLoaded(state, { payload }) {
      state.results = payload;
    },
    /** payload = null là đóng khung đọc. */
    recordOpened(state, { payload }) {
      state.record = payload;
    },
    reportLoaded(state, { payload }) {
      state.report = payload;
    },
    auditLoaded(state, { payload }) {
      state.audit = payload;
    },
    blockedLoaded(state, { payload }) {
      state.blocked = payload;
    },
    faqsLoaded(state, { payload }) {
      state.faqs = payload;
    },
    sentAnnouncementsLoaded(state, { payload }) {
      state.sentAnnouncements = payload;
    },
    hoursLoaded(state, { payload }) {
      state.hours = payload;
    },
    formSaved(state, { payload }) {
      state.saved[payload] = (state.saved[payload] ?? 0) + 1;
    },
  },
  extraReducers: (builder) => builder.addCase(agentActions.loginShown, () => initialState),
});

export const managerActions = managerSlice.actions;
export const selectManager = (state) => state.manager;
export default managerSlice.reducer;
