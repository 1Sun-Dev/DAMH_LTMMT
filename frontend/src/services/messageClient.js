/**
 * Thao tác trên tin đã gửi: cảm xúc, thu hồi, ghim. Màn khách và màn nhân viên dùng chung.
 * Không đổi màn hình trước, đợi server báo lại (message_changed, pinned) để hai bên luôn thấy giống nhau.
 */
export function makeMessageClient({ socket, dispatch, actions, notify }) {
  function command(message) {
    if (!socket.send(message)) notify('Đang mất kết nối, thao tác chưa thực hiện được.');
  }

  return {
    handlers: {
      message_changed: ({ sessionId, message }) => dispatch(actions.messageChanged({ sid: sessionId, message })),
      pinned: ({ sessionId, messageId }) => dispatch(actions.sessionChanged({ sid: sessionId, changes: { pinnedId: messageId } })),
    },
    commands: {
      /** reaction = null là bỏ cảm xúc đã thả. */
      react: (sessionId, messageId, reaction) => command({ type: 'react', sessionId, messageId, reaction }),
      recall: (sessionId, messageId) => command({ type: 'recall', sessionId, messageId }),
      /** messageId = 0 là bỏ ghim. */
      pin: (sessionId, messageId) => command({ type: 'pin', sessionId, messageId }),
    },
  };
}
