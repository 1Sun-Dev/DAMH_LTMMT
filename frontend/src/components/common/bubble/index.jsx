import { cn } from '~/utils/cn';

/** Bong bóng chat lớn trang trí nền, dùng ở landing và màn đăng nhập. className đặt góc đuôi, độ đậm, vị trí. */
export default function Bubble({ dots, className }) {
  return (
    <div className={cn('flex size-shape items-center justify-center gap-5 rounded-shape bg-primary', className)}>
      {dots && [0, 1, 2].map((dot) => <span key={dot} className="size-14 rounded-pill bg-surface" />)}
    </div>
  );
}
