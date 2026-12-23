import { CheckIcon } from '@heroicons/react/24/solid';

import DepartmentList from '~/pages/customer/components/departmentList';
import { getPhases } from '~/pages/customer/helpers';
import { cn } from '~/utils/cn';

/** Cột trái: các phòng ban và khách đang ở chặng nào. Điện thoại ẩn đi để dành chỗ cho khung chat. */
export default function RequestPanel({ session, onDepartment }) {
  const phases = getPhases(session);
  const current = phases.findIndex((phase) => phase.status === session.status);
  return (
    <aside className="hidden w-column shrink-0 overflow-y-auto border-r border-line p-5 md:block">
      <h2 className="mb-3 text-card-title">Phòng ban</h2>
      <DepartmentList value={session.department} onSelect={onDepartment} />
      <h2 className="mt-8 text-card-title">Yêu cầu của bạn</h2>
      <ol className="mt-4 flex flex-col gap-4">
        {phases.map((phase, index) => (
          <li key={phase.status} aria-current={index === current ? 'step' : undefined} className={cn('flex items-center gap-3 text-ui', index === current ? 'font-semibold' : 'text-fg-muted')}>
            <span className={cn('grid size-6 place-items-center rounded-pill border', index <= current ? 'border-primary bg-primary text-heading' : 'border-line-strong')} aria-hidden="true">
              {index < current && <CheckIcon className="size-4" />}
            </span>
            {phase.label}
          </li>
        ))}
      </ol>
    </aside>
  );
}
