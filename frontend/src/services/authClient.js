import { ChatSocket } from '~/services/chatSocket';
import { AGENT_TOKEN, CUSTOMER_OPEN_CHAT, CUSTOMER_OUTBOX, CUSTOMER_TOKEN } from '~/utils/storageKeys';

/** Cất token đúng chỗ mà trang chat của vai trò đó sẽ đọc. */
function saveToken(role, token) {
  if (role !== 'customer') {
    sessionStorage.setItem(AGENT_TOKEN, token);
    return;
  }
  // Có thể là người khác vừa đăng nhập trên cùng máy: không để tin chưa gửi của người trước lọt sang
  localStorage.removeItem(CUSTOMER_OUTBOX);
  localStorage.removeItem(CUSTOMER_OPEN_CHAT);
  localStorage.setItem(CUSTOMER_TOKEN, token);
}

/**
 * Kết nối riêng của trang đăng nhập. Server xem tài khoản rồi trả về vai trò và token,
 * trang chat dùng token đó để vào.
 */
export function createAuthClient({ onConnection, onSignedIn, onError }) {
  const handlers = {
    signed_in({ role, token }) {
      saveToken(role, token);
      onSignedIn(role);
    },
    login_error: (message) => onError(message.message),
    error: (message) => onError(message.message),
    rate_limited: (message) => onError(message.message),
  };

  const socket = new ChatSocket({
    open: () => onConnection(true),
    close: () => onConnection(false),
    message: (message) => handlers[message.type]?.(message),
  });

  /** Mật khẩu không giữ lại để gửi sau: đang mất mạng thì báo ngay. */
  function send(command) {
    if (!socket.send(command)) onError('Đang mất kết nối, thử lại sau giây lát.');
  }

  return {
    start: () => socket.start(),
    stop: () => socket.stop(),
    login: ({ username, password }) => send({ type: 'login', username, password }),
    register: ({ name, username, password }) => send({ type: 'register', name, username, password }),
  };
}
