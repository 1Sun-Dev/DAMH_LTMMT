export const ROUTES = { landing: '/', login: '/login', chat: '/chat', agent: '/agent' };

const DEPARTMENT_PARAM = 'phong';

/** Link vào chat với phòng đã chọn sẵn: /chat?phong=ky-thuat */
export function getChatPath(departmentId) {
  return `${ROUTES.chat}?${DEPARTMENT_PARAM}=${encodeURIComponent(departmentId)}`;
}

/** Đọc lại phòng từ phần ?... của địa chỉ; không có thì trả chuỗi rỗng. */
export function readDepartmentId(search) {
  return new URLSearchParams(search).get(DEPARTMENT_PARAM) ?? '';
}

/** Đăng nhập xong thì về trang của vai trò đó. Giữ lại phần ?phong=... để khách khỏi chọn phòng lần nữa. */
export function getHomePath(role, search = '') {
  return role === 'customer' ? `${ROUTES.chat}${search}` : ROUTES.agent;
}
