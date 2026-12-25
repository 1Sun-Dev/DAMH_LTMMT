// Ba bong bóng chat lớn dưới nền. Mỗi màn có chỗ đứng riêng, lướt sang màn khác thì chúng trôi tới chỗ mới.
// x, y tính từ góc trên trái cửa sổ. Ở màn có khung chat mẫu, bong bóng đứng phía sau khung để khung nổi lên.
const at = (x, y, scale, rotate = 0) => ({ x: `${x}vw`, y: `${y}vh`, scale, rotate });

export const BACKDROP = {
  doors: [at(58, -22, 1.1, 8), at(-14, 48, 0.7, -10), at(40, 30, 0.35, 0)],
  queue: [at(52, 12, 1.2, -6), at(-18, -20, 0.6, 12), at(30, 66, 0.4, 8)],
  chat: [at(60, -10, 1.3, 4), at(-10, 60, 0.75, -8), at(34, -8, 0.3, -12)],
  offline: [at(46, 34, 1.15, 14), at(-20, 20, 0.55, 6), at(76, -14, 0.5, -6)],
  transfer: [at(64, 6, 1.35, -10), at(-12, -24, 0.8, -4), at(26, 62, 0.35, 10)],
  path: [at(-12, 40, 1.3, 6), at(66, -44, 0.9, -8), at(74, 60, 0.4, 12)],
  rate: [at(50, -16, 1.4, 0), at(-16, 52, 0.9, 10), at(36, 66, 0.3, -8)],
};
