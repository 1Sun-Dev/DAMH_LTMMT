// Trạng thái các file đang gửi, dùng chung cho màn khách và màn nhân viên.
// uploads: [{ sid, cid, kind, name, size, progress, error }]
// Chỉ giữ thông tin để vẽ; bản thân file (File) nằm ở services/uploader.js vì Redux không chứa được File.

const findUpload = (state, cid) => state.uploads.find((item) => item.cid === cid);

/** Bỏ file khỏi danh sách đang gửi: gửi xong, hoặc người dùng bấm Bỏ. */
export function removeUpload(state, cid) {
  state.uploads = state.uploads.filter((item) => item.cid !== cid);
}

export const uploadReducers = {
  uploadStarted(state, { payload }) {
    state.uploads.push({ ...payload, progress: 0, error: null });
  },
  uploadProgressed(state, { payload: { cid, progress } }) {
    const item = findUpload(state, cid);
    if (item) item.progress = progress;
  },
  uploadFailed(state, { payload: { cid, error } }) {
    const item = findUpload(state, cid);
    if (item) item.error = error;
  },
  uploadRetried(state, { payload }) {
    const item = findUpload(state, payload);
    if (!item) return;
    item.error = null;
    item.progress = 0;
  },
  uploadDismissed(state, { payload }) {
    removeUpload(state, payload);
  },
};
