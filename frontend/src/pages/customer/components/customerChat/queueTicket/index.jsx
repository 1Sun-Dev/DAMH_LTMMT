/** Phiếu số thứ tự, như lấy số ở quầy: khách biết mình đứng thứ mấy và làm gì trong lúc chờ. */
export default function QueueTicket({ position, departmentName }) {
  const ahead = position - 1;
  return (
    <section aria-live="polite" className="flex items-center gap-4 border-b border-line bg-primary-soft px-5 py-4">
      <div className="shrink-0 border-r border-dashed border-primary-deep pr-4 text-center">
        <span className="block text-tiny">Số thứ tự</span>
        <strong className="text-page-title">{position || '…'}</strong>
      </div>
      <div className="min-w-0">
        <p className="font-semibold">{ahead > 0 ? `Còn ${ahead} người trước bạn` : 'Bạn là người tiếp theo'}{departmentName && ` ở phòng ${departmentName}`}</p>
        <p className="text-ui">Bạn cứ nhắn trước chi tiết, nhân viên sẽ đọc ngay khi vào.</p>
      </div>
    </section>
  );
}
