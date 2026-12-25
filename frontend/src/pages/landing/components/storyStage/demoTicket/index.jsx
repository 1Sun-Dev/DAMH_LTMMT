import { AnimatePresence, m } from 'framer-motion';

/** Phiếu số lớn, số cũ trượt lên và số mới trồi vào như bảng gọi số ở quầy. */
export default function DemoTicket({ number, departmentName }) {
  return (
    <div className="m-auto w-full max-w-menu shrink-0 overflow-hidden rounded-tile bg-primary text-center">
      <p className="px-4 pt-3 font-semibold">Phòng {departmentName}</p>
      <div className="grid h-20 md:h-ticket place-items-center overflow-hidden">
        <AnimatePresence initial={false}>
          <m.strong key={number} className="col-start-1 row-start-1 text-6xl md:text-ticket" initial={{ y: '100%', opacity: 0 }} animate={{ y: 0, opacity: 1 }} exit={{ y: '-100%', opacity: 0 }} transition={{ type: 'spring', stiffness: 260, damping: 26 }}>{number}</m.strong>
        </AnimatePresence>
      </div>
      <p className="border-t border-dashed border-heading px-4 py-2 text-ui">{number > 1 ? `Còn ${number - 1} người trước bạn` : 'Bạn là người tiếp theo'}</p>
    </div>
  );
}
