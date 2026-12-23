function getText(hasSessions, paused) {
  if (hasSessions) return ['Chọn một khách để chat', 'Danh sách khách của bạn nằm ở cột bên trái.'];
  if (paused) return ['Bạn đang tạm nghỉ', 'Bấm "Nhận khách lại" khi sẵn sàng.'];
  return ['Bạn đang sẵn sàng nhận khách', 'Khi có người vào hàng đợi, hệ thống tự chuyển tới bạn.'];
}

/** Bên phải khi chưa mở khách nào. */
export default function EmptyPane({ hasSessions, paused }) {
  const [title, detail] = getText(hasSessions, paused);
  return (
    <main className="hidden flex-1 flex-col items-center justify-center bg-canvas p-6 text-center md:flex">
      <h1 className="text-xl font-bold">{title}</h1>
      <p className="mt-1 text-fg-muted">{detail}</p>
    </main>
  );
}
