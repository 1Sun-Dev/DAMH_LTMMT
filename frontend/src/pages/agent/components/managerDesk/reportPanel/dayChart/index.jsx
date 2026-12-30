import { useState } from 'react';

import { formatDay } from '~/utils/dateRange';

/** Số cuộc chat mỗi ngày. Rê chuột vào cột để đọc số; bảng "Số liệu từng ngày" bên dưới có đủ cho người không rê được. */
export default function DayChart({ days }) {
  const [hovered, setHovered] = useState(null);
  const max = Math.max(1, ...days.map((day) => day.total));
  const shown = hovered === null ? null : days[hovered];

  return (
    <figure className="rounded-tile border border-line p-4">
      <figcaption className="flex items-baseline justify-between gap-3">
        <span className="font-semibold">Số cuộc chat mỗi ngày</span>
        <span className="text-ui text-fg-muted">{shown ? `${formatDay(shown.name)}: ${shown.total} cuộc` : `Ngày nhiều nhất: ${Math.max(...days.map((day) => day.total))} cuộc`}</span>
      </figcaption>
      <div className="mt-4 flex h-32 items-stretch gap-0.5 border-b border-line-strong" role="img" aria-label={`Biểu đồ cột số cuộc chat từ ${formatDay(days[0].name)} đến ${formatDay(days[days.length - 1].name)}`} onPointerLeave={() => setHovered(null)}>
        {days.map((day, index) => (
          <span key={day.name} className="flex flex-1 items-end justify-center" onPointerEnter={() => setHovered(index)}>
            <span className={`w-full max-w-6 rounded-t ${hovered === index ? 'bg-heading' : 'bg-primary-deep'}`} style={{ height: `${(day.total / max) * 100}%` }} />
          </span>
        ))}
      </div>
      <div className="mt-1 flex justify-between text-tiny text-fg-muted">
        <span>{formatDay(days[0].name)}</span>
        <span>{formatDay(days[days.length - 1].name)}</span>
      </div>
    </figure>
  );
}
