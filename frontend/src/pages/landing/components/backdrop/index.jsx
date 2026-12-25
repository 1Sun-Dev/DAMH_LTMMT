import { m } from 'framer-motion';

import Bubble from '~/components/common/bubble';
import { BACKDROP, EASE_OUT } from '~/pages/landing/constants';

// Góc nhọn là "đuôi" của bong bóng: hai cái của mình, một cái của người bên kia
const LOOKS = ['rounded-br-none opacity-20', 'rounded-bl-none opacity-25', 'rounded-br-none opacity-30'];

/** Nền sống động của landing. Chỉ để trang trí, trôi xong cùng lúc với chữ nên không kéo dài hơn nhịp lướt. */
export default function Backdrop({ screenId }) {
  return (
    <div aria-hidden="true" className="pointer-events-none absolute inset-0 overflow-hidden">
      {BACKDROP[screenId].map((spot, index) => (
        <m.div key={LOOKS[index]} initial={false} animate={spot} transition={{ duration: 0.8, ease: EASE_OUT }} className="absolute left-0 top-0 size-shape">
          <Bubble dots={index === 1} className={LOOKS[index]} />
        </m.div>
      ))}
    </div>
  );
}
