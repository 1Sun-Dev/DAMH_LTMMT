import { useState } from 'react';

import Avatar from '~/components/common/avatar';
import ProfileDialog from '~/components/common/profileDialog';

/** Bấm vào ảnh đại diện của mình để mở hộp profile. */
export default function ProfileButton({ profile, message, roleLabel, contactHint, online, className }) {
  const [open, setOpen] = useState(false);

  return (
    <>
      <button type="button" aria-label="Mở thông tin của bạn" title={`${profile.name}: xem và sửa thông tin`} className={className} onClick={() => setOpen(true)}>
        <Avatar name={profile.name} image={profile.avatar} online={online} />
      </button>
      <ProfileDialog open={open} profile={profile} message={message} roleLabel={roleLabel} contactHint={contactHint} onClose={() => setOpen(false)} />
    </>
  );
}
