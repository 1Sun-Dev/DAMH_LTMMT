import { Button } from '~/components/ui/button';

/** Dải nhắc đang tạm nghỉ, để nhân viên không quên bật nhận khách lại. */
export default function PausedBar({ onResume }) {
  return (
    <div role="status" className="flex items-center gap-3 bg-warning-soft px-4 py-3 text-ui text-warning">
      <p className="min-w-0 flex-1">Đang tạm nghỉ, không nhận khách mới.</p>
      <Button variant="outline" className="shrink-0 px-4" onClick={onResume}>Nhận khách lại</Button>
    </div>
  );
}
