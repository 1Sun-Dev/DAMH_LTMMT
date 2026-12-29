import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';
import { checkNewPassword } from '~/utils/checkNewPassword';

const EMPTY = { oldPassword: '', newPassword: '', again: '' };

/** Đổi mật khẩu: phải nhập mật khẩu hiện tại, mật khẩu mới gõ hai lần cho chắc. */
export default function PasswordForm() {
  const chat = useChat();
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const change = (key) => (event) => setForm({ ...form, [key]: event.target.value });

  const submit = (event) => {
    event.preventDefault();
    const problem = checkNewPassword(form.newPassword, form.again);
    setError(problem);
    if (problem) return;
    chat.changePassword(form.oldPassword, form.newPassword);
    setForm(EMPTY); // không giữ mật khẩu trên màn lâu hơn cần thiết
  };

  return (
    <form onSubmit={submit} className="mt-6 flex flex-col gap-4 border-t border-line pt-6">
      <h3 className="text-ui font-semibold text-fg-muted">Đổi mật khẩu</h3>
      <FormField id="password-old" label="Mật khẩu hiện tại" type="password" value={form.oldPassword} onChange={change('oldPassword')} maxLength={200} autoComplete="current-password" required />
      <FormField id="password-new" label="Mật khẩu mới (ít nhất 8 ký tự)" type="password" value={form.newPassword} onChange={change('newPassword')} maxLength={200} autoComplete="new-password" required />
      <FormField id="password-again" label="Nhập lại mật khẩu mới" type="password" value={form.again} onChange={change('again')} maxLength={200} autoComplete="new-password" required />
      {error && <p role="alert" className="text-label text-danger">{error}</p>}
      <Button type="submit" variant="outline" className="self-end">Đổi mật khẩu</Button>
    </form>
  );
}
