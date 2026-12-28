import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';

/** Họ tên (bắt buộc), số điện thoại và email (không bắt buộc). Server làm sạch và kiểm tra lại. */
export default function ProfileForm({ profile, contactHint }) {
  const chat = useChat();
  const [form, setForm] = useState({ name: profile.name, phone: profile.phone ?? '', email: profile.email ?? '' });
  const change = (key) => (event) => setForm({ ...form, [key]: event.target.value });

  const submit = (event) => {
    event.preventDefault();
    chat.saveProfile(form);
  };

  return (
    <form onSubmit={submit} className="mt-6 flex flex-col gap-4">
      <h3 className="text-ui font-semibold text-fg-muted">Thông tin cá nhân</h3>
      <FormField id="profile-name" label="Họ tên" value={form.name} onChange={change('name')} maxLength={50} autoComplete="name" required />
      <FormField id="profile-phone" label="Số điện thoại (không bắt buộc)" type="tel" value={form.phone} onChange={change('phone')} maxLength={20} autoComplete="tel" placeholder="0901 234 567" />
      <FormField id="profile-email" label="Email (không bắt buộc)" type="email" value={form.email} onChange={change('email')} maxLength={100} autoComplete="email" placeholder="ten@gmail.com" />
      <p className="text-tiny text-fg-muted">{contactHint}</p>
      <Button type="submit" className="self-end">Lưu thông tin</Button>
    </form>
  );
}
