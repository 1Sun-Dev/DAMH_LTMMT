import { useState } from 'react';

import { buildLinePath, formatClock } from '~/pages/agent/helpers';

const WIDTH = 600;
const HEIGHT = 120;

/**
 * Biểu đồ số frame mỗi giây, tự vẽ bằng SVG. points = [{ts, value}]
 * max dùng chung cho cả hai biểu đồ vào và ra, để nhìn là so sánh được. Rê chuột để đọc từng giây.
 */
export default function TrafficChart({ title, points, max }) {
  const [hovered, setHovered] = useState(null);
  const shown = points[hovered] ?? points[points.length - 1];
  const percent = hovered === null ? 0 : (hovered / Math.max(1, points.length - 1)) * 100;

  const pick = (event) => {
    const box = event.currentTarget.getBoundingClientRect();
    const ratio = (event.clientX - box.left) / box.width;
    setHovered(Math.min(points.length - 1, Math.max(0, Math.round(ratio * (points.length - 1)))));
  };

  return (
    <figure className="rounded-tile border border-line p-4">
      <figcaption className="flex items-baseline justify-between gap-3">
        <span className="text-label text-fg-muted">{title}</span>
        <span className="text-ui"><strong>{shown.value} frame/giây</strong> <span className="text-fg-muted">lúc {formatClock(shown.ts)}</span></span>
      </figcaption>
      <div className="relative mt-3" onPointerMove={pick} onPointerLeave={() => setHovered(null)}>
        <svg viewBox={`0 0 ${WIDTH} ${HEIGHT}`} preserveAspectRatio="none" className="block h-32 w-full border-b border-line-strong" role="img" aria-label={`${title}, hiện là ${shown.value} frame mỗi giây`}>
          <path d={buildLinePath(points.map((point) => point.value), max, WIDTH, HEIGHT)} fill="none" strokeWidth="2" strokeLinejoin="round" vectorEffect="non-scaling-stroke" className="stroke-primary-deep" />
        </svg>
        {hovered !== null && <span aria-hidden="true" className="pointer-events-none absolute inset-y-0 w-px bg-fg-muted" style={{ left: `${percent}%` }} />}
      </div>
      <div className="mt-1 flex justify-between text-tiny text-fg-muted">
        <span>{formatClock(points[0].ts)}</span>
        <span>cao nhất trục: {max}</span>
        <span>{formatClock(points[points.length - 1].ts)}</span>
      </div>
    </figure>
  );
}
