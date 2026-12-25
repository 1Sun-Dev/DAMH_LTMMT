import { Link } from 'react-router-dom';

import Logo from '~/components/common/logo';
import { Button } from '~/components/ui/button';
import { ROUTES } from '~/utils/routes';

export default function LandingNavbar({ dark }) {
  return (
    <header className="absolute inset-x-0 top-0 z-20">
      <div className="mx-auto flex h-header max-w-content items-center justify-between gap-4 pl-5 pr-9 md:px-12">
        <Logo className={dark ? 'text-surface' : undefined} />
        <Button asChild variant="outline" className="px-4">
          <Link to={ROUTES.login}>Đăng nhập</Link>
        </Button>
      </div>
    </header>
  );
}
