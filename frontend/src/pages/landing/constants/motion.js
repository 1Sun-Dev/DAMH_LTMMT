// Nhịp chuyển màn: màn cũ đi hết (exit) rồi màn mới mới vào (enter), không bao giờ có hai màn cùng lúc.
// lockMs: khoá sau mỗi nhịp; idleMs: đợi quán tính trackpad ngừng hẳn mới mở khoá.
export const LIFT = { lockMs: 850, idleMs: 120, exit: 0.26, enter: 0.55, stagger: 0.05 };
// Quãng bay: phía dưới thoáng nên đi xa, phía trên có thanh logo nên chỉ nhích nhẹ để không chạm.
export const FLY_PX = { above: -16, below: 56 };
export const EASE_OUT = [0.16, 1, 0.3, 1];
export const EASE_IN = [0.4, 0, 1, 1];

export const WHEEL_STEP_PX = 30;
export const SWIPE_STEP_PX = 50;
export const STEP_KEYS = { ArrowDown: 1, PageDown: 1, ' ': 1, ArrowUp: -1, PageUp: -1 };
