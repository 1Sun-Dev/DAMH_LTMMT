import { MAX_BYTES } from '~/utils/mediaRules';

/** Trình duyệt chỉ cho chụp ở localhost hoặc HTTPS; điện thoại thì chưa có. */
export const canCaptureScreen = () => Boolean(navigator.mediaDevices?.getDisplayMedia);

const toBlob = (canvas, type, quality) => new Promise((resolve) => { canvas.toBlob(resolve, type, quality); });

/** Hộp chọn cửa sổ của trình duyệt cần một chút thời gian để biến mất khỏi màn hình. */
const waitForPicker = () => new Promise((resolve) => { setTimeout(resolve, 400); });

async function drawFrame(stream) {
  const video = document.createElement('video');
  video.srcObject = stream;
  video.muted = true;
  await video.play();
  await waitForPicker();
  const canvas = document.createElement('canvas');
  canvas.width = video.videoWidth;
  canvas.height = video.videoHeight;
  canvas.getContext('2d').drawImage(video, 0, 0);
  return canvas;
}

/** Chụp một khung hình của cửa sổ người dùng chọn. Trả về File ảnh, hoặc null nếu họ bấm hủy. */
export async function captureScreen() {
  let stream;
  try {
    stream = await navigator.mediaDevices.getDisplayMedia({ video: true });
  } catch {
    return null;
  }
  try {
    const canvas = await drawFrame(stream);
    const png = await toBlob(canvas, 'image/png');
    if (png.size <= MAX_BYTES.image) return new File([png], 'chup-man-hinh.png', { type: png.type });
    // Màn hình lớn thì PNG vượt 5 MB, chuyển sang JPEG cho nhẹ
    const jpeg = await toBlob(canvas, 'image/jpeg', 0.9);
    return new File([jpeg], 'chup-man-hinh.jpg', { type: jpeg.type });
  } finally {
    stream.getTracks().forEach((track) => track.stop()); // không tắt thì trình duyệt báo "đang chia sẻ màn hình" mãi
  }
}
