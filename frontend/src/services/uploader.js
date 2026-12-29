import { uploadMedia } from '~/services/mediaClient';
import { newCid } from '~/services/outbox';
import { checkMediaFile } from '~/utils/mediaRules';

/**
 * Gửi ảnh/video cho một màn chat (khách hoặc nhân viên).
 * actions: các action upload* của slice. getToken: token hiện tại. notify: báo lỗi lên màn.
 * File thật giữ trong files (Redux không chứa được File) để bấm Gửi lại không phải chọn lại file.
 */
export function makeUploader({ dispatch, actions, getToken, notify }) {
  const files = new Map(); // cid -> { sid, file }

  async function run(cid) {
    const { sid, file } = files.get(cid);
    const onProgress = (progress) => dispatch(actions.uploadProgressed({ cid, progress }));
    try {
      await uploadMedia({ token: getToken(), sessionId: sid, file, cid, onProgress });
      files.delete(cid);
      dispatch(actions.uploadDismissed(cid)); // tin có file tới qua WebSocket, thường còn tới sớm hơn
    } catch (error) {
      dispatch(actions.uploadFailed({ cid, error: error.message }));
    }
  }

  return {
    send(sid, file) {
      const check = checkMediaFile(file);
      if (check.error) {
        notify(check.error);
        return;
      }
      const cid = newCid();
      files.set(cid, { sid, file });
      dispatch(actions.uploadStarted({ sid, cid, kind: check.kind, name: file.name, size: file.size }));
      run(cid);
    },
    retry(cid) {
      if (!files.has(cid)) return;
      dispatch(actions.uploadRetried(cid));
      run(cid);
    },
    dismiss(cid) {
      files.delete(cid);
      dispatch(actions.uploadDismissed(cid));
    },
  };
}
