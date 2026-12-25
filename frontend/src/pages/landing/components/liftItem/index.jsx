import { m } from 'framer-motion';

import { buildLiftVariants } from '~/pages/landing/helpers/buildLiftVariants';

/** Mảng thứ order trong count mảng của một màn. Trạng thái (enter, center, exit) lấy từ màn cha. */
export default function LiftItem({ order, count, direction, className, children }) {
  return <m.div custom={direction} variants={buildLiftVariants(order, count)} className={className}>{children}</m.div>;
}
