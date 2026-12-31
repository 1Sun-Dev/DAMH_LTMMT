/**
 * Cho trình duyệt tải về một file chữ. Thêm ký tự BOM (U+FEFF) ở đầu để Excel nhận ra UTF-8, không thì tiếng Việt bị lỗi font.
 */
const BOM = '\uFEFF';

export function downloadText(filename, text, type = 'text/csv;charset=utf-8') {
  const blob = new Blob([BOM, text], { type });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(url);
}
