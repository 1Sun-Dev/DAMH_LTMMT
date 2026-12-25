import { lazy, Suspense, useEffect } from 'react';
import { Route, Routes, useLocation } from 'react-router-dom';

import LoadingScreen from '~/components/common/loadingScreen';
import NotFoundPage from '~/pages/notFound';
import { ROUTES } from '~/utils/routes';

// Mỗi trang chỉ tải khi mở tới: khách vào thẳng /chat không phải tải hiệu ứng của trang giới thiệu
const LandingPage = lazy(() => import('~/pages/landing'));
const LoginPage = lazy(() => import('~/pages/login'));
const CustomerPage = lazy(() => import('~/pages/customer'));
const AgentPage = lazy(() => import('~/pages/agent'));

export default function App() {
  const { pathname } = useLocation();

  // Đổi trang thì về đầu trang, không giữ chỗ đang cuộn của trang trước
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'instant' });
  }, [pathname]);

  return (
    <Suspense fallback={<LoadingScreen>Đang mở trang…</LoadingScreen>}>
      <Routes>
        <Route path={ROUTES.landing} element={<LandingPage />} />
        <Route path={ROUTES.login} element={<LoginPage />} />
        <Route path={ROUTES.chat} element={<CustomerPage />} />
        <Route path={ROUTES.agent} element={<AgentPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  );
}
