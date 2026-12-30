import { ArrowRightStartOnRectangleIcon, PauseIcon, PlayIcon } from '@heroicons/react/24/outline';

import { useSelector } from 'react-redux';

import CountBadge from '~/components/common/countBadge';
import ProfileButton from '~/components/common/profileButton';
import { selectAgent } from '~/store/slices/agentSlice';
import { cn } from '~/utils/cn';

function RailButton({ label, Icon, className, children, ...props }) {
  return (
    <button type="button" aria-label={label} title={label} className={cn('relative grid size-12 shrink-0 place-items-center rounded-input', className)} {...props}>
      <Icon className="size-6" aria-hidden="true" />
      {children}
    </button>
  );
}

/**
 * Thanh hẹp bên trái: mình là ai, chuyển mục, tạm nghỉ, đăng xuất. tabs = [{id, label, Icon, badge, badgeLabel}]
 * Quản lý không nhận khách nên không truyền onPause, nút tạm nghỉ không hiện.
 */
export default function NavRail({ me, connected, tabs, tab, onTab, paused, onPause, onLogout, className }) {
  const { profileMessage } = useSelector(selectAgent);
  const roleLabel = me.role === 'manager' ? 'Quản lý' : 'Nhân viên';

  return (
    <nav aria-label="Điều hướng" className={cn('flex w-rail shrink-0 flex-col items-center gap-2 border-r border-line bg-canvas py-3', className)}>
      <ProfileButton profile={me} message={profileMessage} roleLabel={roleLabel} contactHint="Chỉ quản lý thấy số điện thoại và email của bạn." online={connected} className="mb-3 rounded-pill" />
      {/* Màn thấp không đủ chỗ thì cuộn; px-2 chừa chỗ cho số đếm khỏi bị cắt */}
      <div className="flex min-h-0 flex-1 flex-col items-center gap-2 overflow-y-auto px-2 pt-1">
        {tabs.map(({ id, label, Icon, badge, badgeLabel }) => (
          <RailButton key={id} label={label} Icon={Icon} aria-pressed={tab === id} onClick={() => onTab(id)} className={tab === id ? 'bg-primary' : 'hover:bg-track'}>
            <CountBadge count={badge} label={badgeLabel} className="absolute -right-1 -top-1" />
          </RailButton>
        ))}
      </div>
      <div className="flex flex-col gap-2">
        {onPause && (
          <RailButton label={paused ? 'Nhận khách lại' : 'Tạm nghỉ'} Icon={paused ? PlayIcon : PauseIcon} onClick={() => onPause(!paused)} className={paused ? 'bg-warning-soft text-warning' : 'hover:bg-track'} />
        )}
        <RailButton label="Đăng xuất" Icon={ArrowRightStartOnRectangleIcon} onClick={onLogout} className="hover:bg-track" />
      </div>
    </nav>
  );
}
