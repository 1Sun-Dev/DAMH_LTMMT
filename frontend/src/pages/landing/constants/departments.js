import { ChatBubbleLeftRightIcon, CreditCardIcon, FlagIcon, ShieldCheckIcon, WrenchScrewdriverIcon } from '@heroicons/react/24/outline';

// id phải khớp id phòng ban của server. Trang này là file tĩnh nên không hỏi server.
export const DEPARTMENTS = [
  { id: 'tu-van', name: 'Tư vấn', hint: 'Chọn sản phẩm, hỏi giá', Icon: ChatBubbleLeftRightIcon },
  { id: 'ky-thuat', name: 'Kỹ thuật', hint: 'Máy lỗi, cài đặt', Icon: WrenchScrewdriverIcon },
  { id: 'thanh-toan', name: 'Thanh toán', hint: 'Hoá đơn, hoàn tiền', Icon: CreditCardIcon },
  { id: 'bao-hanh', name: 'Bảo hành', hint: 'Đổi trả, sửa chữa', Icon: ShieldCheckIcon },
  { id: 'khieu-nai', name: 'Khiếu nại', hint: 'Phản ánh dịch vụ', Icon: FlagIcon },
];
