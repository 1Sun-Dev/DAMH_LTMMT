import { Provider, useSelector } from 'react-redux';
import { Navigate } from 'react-router-dom';

import LoadingScreen from '~/components/common/loadingScreen';
import { useChatSession } from '~/hooks/useChatSession';
import { useDocumentTitle } from '~/hooks/useDocumentTitle';
import { AgentDesk, ManagerDesk } from '~/pages/agent/components';
import PasswordGate from '~/pages/agent/components/passwordGate';
import { createAgentChat } from '~/services/agentChat';
import { ChatContext } from '~/services/chatContext';
import { createAgentStore } from '~/store';
import { selectAgent } from '~/store/slices/agentSlice';
import { ROUTES } from '~/utils/routes';

function AgentView() {
  const { view, me, loginReason } = useSelector(selectAgent);
  if (view === 'login') return <Navigate to={ROUTES.login} state={{ reason: loginReason }} replace />;
  if (view === 'desk' && me.mustChangePassword) return <PasswordGate />;
  if (view === 'desk') return me.role === 'manager' ? <ManagerDesk /> : <AgentDesk />;
  return <LoadingScreen>Đang kết nối…</LoadingScreen>;
}

export default function AgentPage() {
  useDocumentTitle('Nhân viên hỗ trợ');
  const { store, chat } = useChatSession(createAgentStore, createAgentChat);
  return (
    <Provider store={store}>
      <ChatContext.Provider value={chat}>
        <AgentView />
      </ChatContext.Provider>
    </Provider>
  );
}
