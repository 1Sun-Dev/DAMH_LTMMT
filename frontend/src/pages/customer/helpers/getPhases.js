import { PHASES } from '~/pages/customer/constants';

/** Khách đã từng được nhân viên nhận chưa. Phiên kết thúc rồi thì xem có quyền chấm sao hoặc đã chấm. */
export function hasMetAgent({ status, canRate, rating }) {
  if (status === 'ended') return Boolean(canRate) || rating > 0;
  return status === 'active';
}

/** Các chặng để vẽ cột tiến trình. Rời đi lúc còn chờ thì bỏ chặng "Đang được hỗ trợ". */
export function getPhases(session) {
  const skipped = session.status === 'ended' && !hasMetAgent(session);
  return skipped ? PHASES.filter((phase) => phase.status !== 'active') : PHASES;
}
