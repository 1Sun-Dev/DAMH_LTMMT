const RETRY_MS = 10000;

/** Vừa tải lại xong mà lỗi tiếp thì thôi, tránh tải lại mãi không dừng. */
export function shouldReload(lastCrash, now) {
  if (!lastCrash) return true;
  return now - JSON.parse(lastCrash).at > RETRY_MS;
}
