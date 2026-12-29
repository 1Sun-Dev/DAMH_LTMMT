import { AGENT_TOKEN, CUSTOMER_TOKEN } from '~/utils/storageKeys';

// Ảnh, video đi bằng HTTP chứ không bằng WebSocket: tin WebSocket của server tối đa 64 KB, video tới 25 MB.
// Token gửi ở header Authorization, không đặt lên URL (URL hay bị lưu vào lịch sử, log).

const FALLBACK_ERROR = 'Không gửi được file, hãy thử lại';

/** viewer = 'customer' | 'agent' (quản lý cũng dùng token của màn nhân viên). */
export const readToken = (viewer) =>
  viewer === 'customer' ? localStorage.getItem(CUSTOMER_TOKEN) : sessionStorage.getItem(AGENT_TOKEN);

function readError(responseText) {
  try {
    return JSON.parse(responseText).error || FALLBACK_ERROR;
  } catch {
    return FALLBACK_ERROR;
  }
}

/**
 * Gửi một file vào phiên chat. Dùng XMLHttpRequest vì fetch chưa báo được đã tải lên bao nhiêu phần trăm.
 * cid là mã tin do trình duyệt đặt: bấm Gửi lại mà lần trước đã tới nơi thì server không thêm tin thứ hai.
 */
export function uploadMedia({ token, sessionId, file, cid, onProgress }) {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open('POST', `/upload?session=${encodeURIComponent(sessionId)}`);
    request.setRequestHeader('Authorization', `Bearer ${token}`);
    request.setRequestHeader('Content-Type', file.type);
    request.setRequestHeader('X-Client-Id', cid);
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) onProgress(Math.round((event.loaded * 100) / event.total));
    };
    request.onload = () => {
      if (request.status === 200) resolve();
      else reject(new Error(readError(request.responseText)));
    };
    request.onerror = () => reject(new Error('Mất kết nối khi gửi file, hãy thử lại'));
    request.send(file);
  });
}

/** Đổi ảnh đại diện (POST /avatar). Ảnh nhỏ nên dùng fetch, không cần báo phần trăm. */
export async function uploadAvatarFile(token, file) {
  let response;
  try {
    response = await fetch('/avatar', {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': file.type },
      body: file,
    });
  } catch {
    throw new Error('Mất kết nối khi gửi ảnh, hãy thử lại');
  }
  if (!response.ok) throw new Error(readError(await response.text()));
}

/** Mã file -> lời hứa trả về địa chỉ blob:, để mỗi file chỉ tải một lần dù được vẽ lại nhiều lần. */
const loaded = new Map();

async function fetchAsBlobUrl(viewer, fileId) {
  const response = await fetch(`/files/${encodeURIComponent(fileId)}`, {
    headers: { Authorization: `Bearer ${readToken(viewer)}` },
  });
  if (!response.ok) throw new Error('Không tải được file');
  const blob = await response.blob();
  return URL.createObjectURL(blob);
}

/**
 * Tải ảnh/video kèm token rồi trả về địa chỉ blob: trong bộ nhớ trình duyệt.
 * Thẻ <img src="/files/..."> không tự gửi được header Authorization, nên phải tải bằng fetch trước.
 */
export function loadMedia(viewer, fileId) {
  if (!loaded.has(fileId)) {
    const promise = fetchAsBlobUrl(viewer, fileId);
    promise.catch(() => loaded.delete(fileId)); // lỗi thì lần sau được thử lại
    loaded.set(fileId, promise);
  }
  return loaded.get(fileId);
}
