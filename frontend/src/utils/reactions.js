/** Sáu cảm xúc, tên khớp với Backend/constants/Reactions.java. Server chỉ lưu tên, hình vẽ nằm ở đây. */
export const REACTIONS = [
  { name: 'heart', icon: '❤️', label: 'Yêu thích' },
  { name: 'like', icon: '👍', label: 'Thích' },
  { name: 'haha', icon: '😆', label: 'Haha' },
  { name: 'wow', icon: '😮', label: 'Ngạc nhiên' },
  { name: 'sad', icon: '😢', label: 'Buồn' },
  { name: 'angry', icon: '😡', label: 'Giận' },
];

/** Cảm xúc của một tin, để vẽ dưới bong bóng. Hai bên thả giống nhau thì gộp một hình, count là 2. */
export function listReactions(reactions = {}) {
  const names = Object.values(reactions);
  return REACTIONS.filter((item) => names.includes(item.name)).map((item) => ({ ...item, count: names.filter((name) => name === item.name).length }));
}
