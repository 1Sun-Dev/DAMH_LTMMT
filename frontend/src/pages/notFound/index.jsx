import { Link } from 'react-router-dom';

import { Button } from '~/components/ui/button';
import { useDocumentTitle } from '~/hooks/useDocumentTitle';
import EntryLayout from '~/layouts/entryLayout';
import { ROUTES } from '~/utils/routes';

export default function NotFoundPage() {
  useDocumentTitle('Không tìm thấy trang');
  return (
    <EntryLayout plain title="Không có trang này" description="Địa chỉ có thể bị gõ sai hoặc trang đã đổi chỗ.">
      <Button asChild size="lg"><Link to={ROUTES.landing}>Về trang giới thiệu</Link></Button>
    </EntryLayout>
  );
}
