import { Provider, useSelector } from 'react-redux';
import { Navigate, useLocation } from 'react-router-dom';

import LoadingScreen from '~/components/common/loadingScreen';
import { useChatSession } from '~/hooks/useChatSession';
import { useDocumentTitle } from '~/hooks/useDocumentTitle';
import { CustomerChat, NewChat } from '~/pages/customer/components';
import { createCustomerChat } from '~/services/customerChat';
import { ChatContext } from '~/services/chatContext';
import { createCustomerStore } from '~/store';
import { getViewedSession, selectCustomer } from '~/store/slices/customerSlice';
import { ROUTES } from '~/utils/routes';

function CustomerView() {
  const customer = useSelector(selectCustomer);
  const { view, authReason } = customer;
  const session = getViewedSession(customer);
  const { search } = useLocation();
  if (view === 'auth') return <Navigate to={`${ROUTES.login}${search}`} state={{ reason: authReason }} replace />;
  if (view === 'loading') return <LoadingScreen>Đang kết nối tới hệ thống hỗ trợ…</LoadingScreen>;
  return session ? <CustomerChat session={session} /> : <NewChat />;
}

export default function CustomerPage() {
  useDocumentTitle('Chat với nhân viên hỗ trợ');
  const { store, chat } = useChatSession(createCustomerStore, createCustomerChat);
  return (
    <Provider store={store}>
      <ChatContext.Provider value={chat}>
        <CustomerView />
      </ChatContext.Provider>
    </Provider>
  );
}
