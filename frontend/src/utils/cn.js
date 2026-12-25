import { clsx } from 'clsx';
import { extendTailwindMerge } from 'tailwind-merge';

// Báo cho tailwind-merge biết các cỡ chữ riêng, nếu không nó tưởng text-ui là màu chữ rồi xoá nhầm.
const twMerge = extendTailwindMerge({
  extend: {
    classGroups: {
      'font-size': [{ text: ['landing-hero', 'landing-screen', 'ticket', 'page-title', 'card-title', 'ui', 'label', 'tiny'] }],
    },
  },
});

/** Gộp class Tailwind, class sau ghi đè class trước khi trùng thuộc tính. */
export function cn(...inputs) {
  return twMerge(clsx(inputs));
}
