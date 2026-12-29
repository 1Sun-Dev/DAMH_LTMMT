/** Số điện thoại và email của một người thành một dòng ngắn, bỏ phần chưa nhập. Không có gì thì "". */
export function formatContact(phone, email) {
  const parts = [];
  if (phone) parts.push(`☎ ${phone}`);
  if (email) parts.push(`✉ ${email}`);
  return parts.join(' · ');
}
