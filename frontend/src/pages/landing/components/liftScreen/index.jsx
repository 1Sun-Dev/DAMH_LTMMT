import { m } from 'framer-motion';

/** Khung của một màn, cao đúng bằng cửa sổ. Bên trong đặt các LiftItem. */
export default function LiftScreen({ children }) {
  return (
    <m.section data-screen initial="enter" animate="center" exit="exit" className="absolute inset-0 overflow-y-auto overflow-x-hidden [scrollbar-width:none]">
      {children}
    </m.section>
  );
}
