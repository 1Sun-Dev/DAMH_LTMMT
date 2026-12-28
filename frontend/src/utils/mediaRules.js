// Quy định file được gửi, khớp với Backend/services/MediaRules.java và Backend/configs/Config.java.
// Trình duyệt kiểm tra trước để báo lỗi ngay, khỏi tải 25 MB lên rồi mới bị từ chối; server vẫn kiểm tra lại.

const MB = 1024 * 1024;

/** Loại file trình duyệt báo -> 'image' | 'video'. */
export const MEDIA_KINDS = {
  'image/jpeg': 'image',
  'image/png': 'image',
  'image/gif': 'image',
  'image/webp': 'image',
  'video/mp4': 'video',
  'video/webm': 'video',
};

export const MAX_BYTES = { image: 5 * MB, video: 25 * MB };

/** Giá trị cho thuộc tính accept của <input type="file">: hộp chọn file chỉ hiện đúng các loại này. */
export const ACCEPT_MEDIA = Object.keys(MEDIA_KINDS).join(',');

const TOO_LARGE = { image: 'Ảnh quá lớn (tối đa 5 MB)', video: 'Video quá lớn (tối đa 25 MB)' };

/** Trả về { kind } nếu gửi được, { error } nếu không. file chỉ cần có type và size. */
export function checkMediaFile(file) {
  const kind = MEDIA_KINDS[file.type];
  if (!kind) return { error: 'Chỉ gửi được ảnh JPG, PNG, GIF, WEBP hoặc video MP4, WEBM' };
  if (file.size === 0) return { error: 'File trống' };
  if (file.size > MAX_BYTES[kind]) return { error: TOO_LARGE[kind] };
  return { kind };
}

/** Ảnh đại diện: chỉ ảnh, tối đa 2 MB (khớp Config.maxAvatarBytes). Trả về lỗi, hoặc null nếu được. */
export function checkAvatarFile(file) {
  if (MEDIA_KINDS[file.type] !== 'image') return 'Ảnh đại diện phải là ảnh JPG, PNG, GIF hoặc WEBP';
  if (file.size === 0) return 'File trống';
  if (file.size > 2 * MB) return 'Ảnh đại diện quá lớn (tối đa 2 MB)';
  return null;
}

/** Chỉ hiện ảnh (không hiện video) trong hộp chọn ảnh đại diện. */
export const ACCEPT_IMAGES = Object.keys(MEDIA_KINDS).filter((type) => MEDIA_KINDS[type] === 'image').join(',');

/** 2048 -> "2 KB", 13 000 000 -> "12,4 MB". */
export function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < MB) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / MB).toFixed(1).replace('.', ',')} MB`;
}

/** Chữ thay cho tin chỉ có file, ví dụ ở dòng xem trước trong danh sách. */
export const attachmentLabel = (kind) => (kind === 'video' ? '🎬 Video' : '📷 Ảnh');
