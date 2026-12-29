import { clsx } from 'clsx';
import { extendTailwindMerge } from 'tailwind-merge';

// Báo cho tailwind-merge biết các cỡ chữ riêng, nếu không nó tưởng text-ui là màu chữ rồi xoá nhầm.
// Các khoảng cách riêng (khớp spacing trong tailwind.config.js) cũng vậy: không khai thì size-control và size-20
// cùng nằm lại, cái nào đứng sau trong CSS thì thắng, truyền className để đổi cỡ sẽ không có tác dụng.
const twMerge = extendTailwindMerge({
  extend: {
    theme: { spacing: ['header', 'control', 'rail', 'column', 'door', 'knob', 'ticket', 'story', 'shape'] },
    classGroups: {
      'font-size': [{ text: ['landing-hero', 'landing-screen', 'ticket', 'page-title', 'card-title', 'ui', 'label', 'tiny'] }],
    },
  },
});

/** Gộp class Tailwind, class sau ghi đè class trước khi trùng thuộc tính. */
export function cn(...inputs) {
  return twMerge(clsx(inputs));
}
