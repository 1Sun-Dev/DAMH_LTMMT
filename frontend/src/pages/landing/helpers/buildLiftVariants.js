import { EASE_IN, EASE_OUT, FLY_PX, LIFT } from '~/pages/landing/constants/motion';

/** Màn mới vào từ đâu và màn cũ đi về đâu, tính theo hướng lướt. */
export const enterFrom = (direction) => (direction > 0 ? FLY_PX.below : FLY_PX.above);
export const exitTo = (direction) => (direction > 0 ? FLY_PX.above : FLY_PX.below);

/**
 * Chuyển động của một mảng trên màn. direction 1 là lướt xuống, -1 là lướt ngược.
 * Bay ra: cả màn đi cùng lúc nên các mảng giữ nguyên khoảng cách.
 * Trồi vào: mảng nằm phía trước theo hướng bay vào trước, nên mảng sau không đâm vào nó.
 */
export function buildLiftVariants(order, count) {
  return {
    enter: (direction) => ({ y: enterFrom(direction), opacity: 0 }),
    center: (direction) => {
      const turn = direction > 0 ? order : count - 1 - order;
      return { y: 0, opacity: 1, transition: { duration: LIFT.enter, ease: EASE_OUT, delay: turn * LIFT.stagger } };
    },
    exit: (direction) => ({ y: exitTo(direction), opacity: 0, transition: { duration: LIFT.exit, ease: EASE_IN } }),
  };
}
