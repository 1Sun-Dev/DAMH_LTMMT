import { useEffect, useRef } from 'react';
import { XMarkIcon } from '@heroicons/react/24/outline';

import AvatarPicker from '~/components/common/profileDialog/avatarPicker';
import PasswordForm from '~/components/common/profileDialog/passwordForm';
import ProfileForm from '~/components/common/profileDialog/profileForm';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';

const TONES = { ok: 'text-success', error: 'text-danger', info: 'text-fg-muted' };

/**
 * Hộp profile, dùng chung cho khách, nhân viên, quản lý. Mở ngay trên màn chat nên không bị rời cuộc chat.
 * profile = {username, name, phone, email, avatar}. message = câu báo kết quả {tone, text} hoặc null.
 */
export default function ProfileDialog({ open, profile, message, roleLabel, contactHint, onClose }) {
  const ref = useRef(null);
  const notice = useRef(null);
  const chat = useChat();

  useEffect(() => {
    if (open) ref.current.showModal();
    else ref.current.close();
  }, [open]);

  // Câu báo nằm ở đầu hộp; người dùng đang ở phần đổi mật khẩu phía dưới thì cuộn lên cho thấy
  useEffect(() => {
    if (message) notice.current?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }, [message]);

  const close = () => {
    chat.clearProfileMessage();
    onClose();
  };

  return (
    <dialog ref={ref} onClose={close} aria-labelledby="profile-title" className="m-auto max-h-dialog w-full max-w-md overflow-y-auto rounded-panel bg-surface p-6 text-fg shadow-menu backdrop:bg-canvas-dark/50">
      {open && (
        <>
          <div className="flex items-center justify-between gap-3">
            <h2 id="profile-title" className="text-card-title">Thông tin của bạn</h2>
            <Button variant="ghost" size="icon" aria-label="Đóng" onClick={close}>
              <XMarkIcon className="size-5" aria-hidden="true" />
            </Button>
          </div>
          <AvatarPicker profile={profile} roleLabel={roleLabel} />
          {message && <p ref={notice} role="status" className={`mt-4 text-label ${TONES[message.tone]}`}>{message.text}</p>}
          {/* key đổi khi server lưu xong: form hiện lại đúng bản đã làm sạch (vd. email viết thường) */}
          <ProfileForm key={`${profile.name}|${profile.phone}|${profile.email}`} profile={profile} contactHint={contactHint} />
          <PasswordForm />
        </>
      )}
    </dialog>
  );
}
