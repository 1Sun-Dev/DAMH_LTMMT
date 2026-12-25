/**
 * Dải báo mất mạng (giữ tới khi nối lại) và thông báo ngắn từ server.
 * Lúc trống thì tách khỏi bố cục để không để lại khoảng hở trong form.
 */
export default function Notice({ connected, text }) {
  return (
    <div aria-live="polite" className="text-ui empty:absolute">
      {!connected && <p className="bg-warning-soft px-5 py-2 text-warning">Mất kết nối. Đang thử lại, tin bạn gửi sẽ được giữ lại.</p>}
      {text && <p className="bg-track px-5 py-2">{text}</p>}
    </div>
  );
}
