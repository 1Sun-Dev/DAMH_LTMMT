import { useState } from 'react';

import FormField from '~/components/common/formField';
import Notice from '~/components/common/notice';
import { Button } from '~/components/ui/button';
import { useDocumentTitle } from '~/hooks/useDocumentTitle';
import EntryLayout from '~/layouts/entryLayout';
import { AUTH_TEXT } from '~/pages/login/constants';
import { getAuthError } from '~/pages/login/helpers';
import { useAuth } from '~/pages/login/hooks/useAuth';

/** Một trang đăng nhập cho mọi vai trò. Khách chưa có tài khoản thì đăng ký ngay tại đây. */
export default function LoginPage() {
  const { connected, sending, error, setError, submit } = useAuth();
  const [registering, setRegistering] = useState(false);
  const [name, setName] = useState('');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const text = registering ? AUTH_TEXT.register : AUTH_TEXT.login;
  useDocumentTitle(text.title);

  const onSubmit = (event) => {
    event.preventDefault();
    const invalid = getAuthError({ name, username, password }, registering);
    if (invalid) setError(invalid);
    else submit({ name: name.trim(), username: username.trim(), password }, registering);
  };

  const switchMode = () => {
    setRegistering(!registering);
    setPassword('');
    setError('');
  };

  return (
    <EntryLayout title={text.title} description={text.description}>
      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
        <Notice connected={connected} />
        {registering && <FormField id="name" label="Họ tên" value={name} onChange={(event) => setName(event.target.value)} maxLength={50} autoComplete="name" />}
        <FormField id="username" label="Tên đăng nhập" value={username} onChange={(event) => setUsername(event.target.value)} maxLength={30} autoComplete="username" autoCapitalize="none" spellCheck={false} />
        <FormField id="password" label="Mật khẩu" type="password" value={password} onChange={(event) => setPassword(event.target.value)} maxLength={200} autoComplete={registering ? 'new-password' : 'current-password'} />
        <p role="alert" className="text-ui text-danger empty:hidden">{error}</p>
        <Button type="submit" size="lg" disabled={sending}>{sending ? 'Đang xử lý' : text.action}</Button>
        <p className="text-center text-ui text-fg-muted">
          {text.question}{' '}
          <button type="button" onClick={switchMode} className="min-h-control font-semibold text-primary-deep underline underline-offset-4">{text.switchTo}</button>
        </p>
      </form>
    </EntryLayout>
  );
}
