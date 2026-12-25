import { getUnseenId } from '~/services/getUnseenId';

/**
 * Báo server mình đã đọc tới tin nào. Chỉ báo khi cuộc chat đang mở trên màn và tab đang hiện:
 * thu nhỏ trình duyệt thì chưa tính là đã xem.
 * getSession trả về cuộc đang mở, send(sid, upTo) trả về false nếu mất mạng.
 */
export function makeSeenReporter(getSession, side, send) {
  const reported = new Map(); // mã cuộc chat -> số tin đã báo, để không báo lại
  let signedIn = false;

  function report() {
    if (!signedIn || document.visibilityState !== 'visible') return;
    const session = getSession();
    if (!session) return;
    const upTo = getUnseenId(session, side);
    if (upTo <= (reported.get(session.id) ?? 0)) return;
    if (send(session.id, upTo)) reported.set(session.id, upTo);
  }

  document.addEventListener('visibilitychange', report);

  return {
    report,
    /** Vào lại xong: quên những gì đã báo, vì tin báo lúc rớt mạng có thể chưa tới server. */
    resume() {
      reported.clear();
      signedIn = true;
    },
    /** Mất mạng: chờ đăng nhập lại rồi mới báo tiếp. */
    pause() {
      signedIn = false;
    },
    stop: () => document.removeEventListener('visibilitychange', report),
  };
}
