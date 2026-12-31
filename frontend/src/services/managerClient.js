import { managerActions as actions } from '~/store/slices/managerSlice';

/** Lệnh chỉ quản lý dùng: tra cứu chat cũ, báo cáo, nhật ký, cài đặt. command = gửi lệnh, mất mạng thì tự báo. */
export function makeManagerClient({ dispatch, command, notify }) {
  return {
    handlers: {
      chat_results: ({ total, items }) => dispatch(actions.resultsLoaded({ total, items })),
      chat_record: ({ session }) => dispatch(actions.recordOpened(session)),
      report: ({ report }) => dispatch(actions.reportLoaded(report)),
      audit: ({ items }) => dispatch(actions.auditLoaded(items)),
      blocked_customers: ({ items }) => dispatch(actions.blockedLoaded(items)),
      hours: ({ hours }) => dispatch(actions.hoursLoaded(hours)),
      sent_announcements: ({ items }) => dispatch(actions.sentAnnouncementsLoaded(items)),
      faqs: ({ items }) => dispatch(actions.faqsLoaded(items)),
      /** Một cuộc chat để khách chờ trả lời quá lâu. Danh sách cuộc chat tự tô đỏ theo tin active_chats. */
      reply_overdue: ({ customerName, agentName, minutes }) => notify(`${customerName} đã chờ ${agentName} trả lời ${minutes} phút.`),
      saved({ kind, message }) {
        dispatch(actions.formSaved(kind));
        notify(message);
      },
    },
    commands: {
      updateAgent: (agent) => command({ type: 'agent_update', ...agent }),
      resetAgentPassword: (username, password) => command({ type: 'agent_reset_password', username, password }),
      /** filter = {text, department, agent, from, to}; ngày dạng 2026-12-30. */
      searchRecords: (filter) => command({ type: 'chat_search', ...filter }),
      openRecord: (sessionId) => command({ type: 'chat_record', sessionId }),
      closeRecord: () => dispatch(actions.recordOpened(null)),
      loadReport: (from, to) => command({ type: 'report', from, to }),
      loadAudit: () => command({ type: 'audit' }),
      createDepartment: (name) => command({ type: 'department_create', name }),
      renameDepartment: (id, name) => command({ type: 'department_rename', id, name }),
      hideDepartment: (id, hidden) => command({ type: 'department_hide', id, hidden }),
      saveHours: (hours) => command({ type: 'hours_save', ...hours }),
      /** Không có id là thêm câu mới. */
      saveTemplate: (template) => command({ type: 'template_save', ...template }),
      removeTemplate: (id) => command({ type: 'template_remove', id }),
      /** Không có id là thêm câu mới. keywords = các cụm từ khóa cách nhau bằng dấu phẩy. */
      saveFaq: (faq) => command({ type: 'faq_save', ...faq }),
      removeFaq: (id) => command({ type: 'faq_remove', id }),
      blockCustomer: (username, reason) => command({ type: 'customer_block', username, reason }),
      unblockCustomer: (username) => command({ type: 'customer_unblock', username }),
      loadBlocked: () => command({ type: 'blocked_customers' }),
      /** target = all | department | agent; targetId = mã phòng hoặc tên đăng nhập. */
      announce: (target, targetId, text) => command({ type: 'announce', target, targetId, text }),
    },
  };
}
