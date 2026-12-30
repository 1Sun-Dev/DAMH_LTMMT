/** Thêm câu mẫu vào sau chữ đang gõ dở, không làm mất chữ đó. */
export function insertText(draft, text) {
  if (!draft.trim()) return text;
  return `${draft.trimEnd()} ${text}`;
}
