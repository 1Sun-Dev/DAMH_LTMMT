import { useEffect, useState } from 'react';

/** Giờ hiện tại, tự cập nhật theo chu kỳ để dòng "chờ 5 phút" không đứng yên. */
export function useNow(intervalMs) {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), intervalMs);
    return () => clearInterval(timer);
  }, [intervalMs]);
  return now;
}
