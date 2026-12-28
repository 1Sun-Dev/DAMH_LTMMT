import { uploadAvatarFile } from '~/services/mediaClient';
import { checkAvatarFile } from '~/utils/mediaRules';

/** Câu báo khi xong, theo việc vừa làm. */
const DONE = {
  save: 'Đã lưu thông tin.',
  avatar: 'Đã đổi ảnh đại diện.',
  remove: 'Đã bỏ ảnh đại diện.',
  password: 'Đã đổi mật khẩu. Nơi khác đang đăng nhập bằng mật khẩu cũ sẽ phải đăng nhập lại.',
};

/**
 * Lệnh của hộp profile, dùng chung cho màn khách và màn nhân viên.
 * socket: kết nối chat. actions: action của slice (profileSaved, profileMessageChanged).
 * getToken/setToken: đọc, cất token của màn đó (đổi mật khẩu thì server cấp token mới).
 * Server trả lỗi bằng tin "error" chung, nên phải nhớ đang chờ việc gì (waiting) để biết lỗi đó là của hộp profile.
 */
export function makeProfileClient({ socket, dispatch, actions, getToken, setToken }) {
  let waiting = null; // 'save' | 'password' | 'avatar' | 'remove' | null

  const show = (tone, text) => dispatch(actions.profileMessageChanged({ tone, text }));

  function command(kind, message) {
    waiting = kind;
    if (!socket.send(message)) {
      waiting = null;
      show('error', 'Đang mất kết nối, thử lại sau giây lát.');
    }
  }

  return {
    save: (form) => command('save', { type: 'profile_update', ...form }),
    changePassword: (oldPassword, newPassword) => command('password', { type: 'password_change', oldPassword, newPassword }),
    removeAvatar: () => command('remove', { type: 'avatar_remove' }),
    /** Ảnh đi bằng HTTP; xong thì server vẫn gửi "profile_saved" qua WebSocket như các việc khác. */
    async uploadAvatar(file) {
      const error = checkAvatarFile(file);
      if (error) {
        show('error', error);
        return;
      }
      waiting = 'avatar';
      show('info', 'Đang tải ảnh lên…');
      try {
        await uploadAvatarFile(getToken(), file);
      } catch (uploadError) {
        waiting = null;
        show('error', uploadError.message);
      }
    },
    handlers: {
      profile_saved({ profile }) {
        dispatch(actions.profileSaved(profile));
        if (waiting) show('ok', DONE[waiting]);
        waiting = null;
      },
      password_changed({ token }) {
        setToken(token);
        show('ok', DONE.password);
        waiting = null;
      },
    },
    /** Lỗi của việc đang chờ thì hiện trong hộp profile và trả true; không phải thì để màn chat tự báo. */
    handleError(text) {
      if (!waiting) return false;
      waiting = null;
      show('error', text);
      return true;
    },
    clearMessage: () => dispatch(actions.profileMessageChanged(null)),
  };
}
