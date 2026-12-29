import { useRef } from 'react';

import Avatar from '~/components/common/avatar';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';
import { ACCEPT_IMAGES } from '~/utils/mediaRules';

/** Ảnh đại diện cỡ lớn, nút đổi ảnh và bỏ ảnh. */
export default function AvatarPicker({ profile, roleLabel }) {
  const chat = useChat();
  const picker = useRef(null);

  const pick = (event) => {
    const file = event.target.files[0];
    event.target.value = ''; // chọn lại đúng ảnh đó vẫn gửi được
    if (file) chat.uploadAvatar(file);
  };

  return (
    <div className="mt-4 flex items-center gap-4">
      <Avatar name={profile.name} image={profile.avatar} className="size-20 text-page-title" />
      <div className="flex min-w-0 flex-col gap-2">
        <p className="truncate text-ui text-fg-muted">@{profile.username} · {roleLabel}</p>
        <div className="flex flex-wrap gap-2">
          <input ref={picker} type="file" accept={ACCEPT_IMAGES} className="hidden" onChange={pick} />
          <Button variant="outline" className="h-9 px-4" onClick={() => picker.current.click()}>Đổi ảnh</Button>
          {profile.avatar && <Button variant="ghost" className="h-9 px-4" onClick={chat.removeAvatar}>Bỏ ảnh</Button>}
        </div>
        <p className="text-tiny text-fg-muted">Ảnh JPG, PNG, GIF, WEBP, tối đa 2 MB.</p>
      </div>
    </div>
  );
}
