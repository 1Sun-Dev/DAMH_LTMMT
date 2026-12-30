import { ClockIcon } from '@heroicons/react/24/outline';
import { useSelector } from 'react-redux';

import { selectCustomer } from '~/store/slices/customerSlice';

/** Dải báo đang ngoài giờ làm việc. Trong giờ thì không hiện gì. */
export default function HoursNotice() {
  const { hours } = useSelector(selectCustomer);
  if (hours.open) return null;
  return (
    <section role="status" className="flex items-start gap-3 border-b border-line bg-warning-soft px-5 py-3">
      <ClockIcon className="mt-0.5 size-5 shrink-0 text-warning" aria-hidden="true" />
      <p className="text-ui"><b>Hiện đang ngoài giờ làm việc.</b> Giờ làm: {hours.text}. Bạn cứ gửi vấn đề, rồi để lại số để chúng tôi liên hệ lại.</p>
    </section>
  );
}
