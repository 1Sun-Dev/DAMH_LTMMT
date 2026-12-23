import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';

import { createAuthClient } from '~/services/authClient';
import { getHomePath } from '~/utils/routes';

/** Gửi form đăng nhập, đăng ký; đúng thì chuyển sang trang của vai trò. */
export function useAuth() {
  const { search, state } = useLocation();
  const navigate = useNavigate();
  const client = useRef(null);
  const [connected, setConnected] = useState(true);
  const [sending, setSending] = useState(false);
  // Trang chat đưa về đây kèm lý do, vd. phiên đăng nhập hết hạn
  const [error, setError] = useState(state?.reason ?? '');

  useEffect(() => {
    client.current = createAuthClient({
      onConnection(online) {
        setConnected(online);
        setSending(false);
      },
      onSignedIn: (role) => navigate(getHomePath(role, search), { replace: true }),
      onError(text) {
        setSending(false);
        setError(text);
      },
    });
    client.current.start();
    return client.current.stop;
  }, [navigate, search]);

  const submit = (form, registering) => {
    setError('');
    setSending(true);
    if (registering) client.current.register(form);
    else client.current.login(form);
  };

  return { connected, sending, error, setError, submit };
}
