/** Báo "đang gõ": bật khi gõ, tự tắt sau 2s ngừng gõ. send(on) gửi lên server. */
export function makeTypingNotifier(send) {
  let on = false, timer = null;
  function stop() {
    clearTimeout(timer);
    if (on) { on = false; send(false); }
  }
  function poke() {
    if (!on) { on = true; send(true); }
    clearTimeout(timer);
    timer = setTimeout(stop, 2000);
  }
  return { poke, stop };
}
