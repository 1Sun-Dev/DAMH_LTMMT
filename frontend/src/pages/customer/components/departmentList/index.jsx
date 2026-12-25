import { useSelector } from 'react-redux';

import CountBadge from '~/components/common/countBadge';
import { getDepartmentHint } from '~/pages/customer/helpers';
import { selectCustomer } from '~/store/slices/customerSlice';
import { cn } from '~/utils/cn';

/** Danh sách phòng ban do server gửi, phòng đang chọn được tô màu. Phòng nào đang có cuộc chat thì ghi rõ, có tin mới thì hiện số. className quyết định xếp dọc hay chia cột. */
export default function DepartmentList({ value, onSelect, className }) {
  const { departments, sessions } = useSelector(selectCustomer);
  return (
    <div role="group" aria-label="Phòng ban" className={cn('grid gap-1', className)}>
      {departments.map((item) => {
        const selected = item.id === value;
        const session = sessions.find((one) => one.department === item.id);
        return (
          <button key={item.id} type="button" aria-pressed={selected} onClick={() => onSelect(item)} className={cn('flex min-h-control flex-col justify-center rounded-input px-4 py-2 text-left text-ui', selected ? 'bg-primary' : 'hover:bg-hover')}>
            <span className="flex items-center justify-between gap-2 font-semibold">{item.name}<CountBadge count={session?.unread} /></span>
            <span className={cn('text-tiny', selected ? 'text-heading' : 'text-fg-muted')}>{getDepartmentHint(item, session)}</span>
          </button>
        );
      })}
    </div>
  );
}
