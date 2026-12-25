export const DEMO_AGENTS = ['Minh Châu', 'Quốc Dũng'];

// Lời thoại mẫu đổi theo phòng khách vừa chọn ở màn đầu
export const DEMO_SCRIPTS = {
  'tu-van': { issue: 'Mình cần laptop học lập trình, tầm 15 triệu.', reply: 'Bạn có hay mang đi học không ạ?', followUp: 'Có, ngày nào cũng mang.', handover: 'Chào bạn, mình gợi ý hai mẫu nhẹ nhé.' },
  'ky-thuat': { issue: 'Máy mình không lên nguồn.', reply: 'Bạn cắm sạc thì đèn có sáng không ạ?', followUp: 'Đèn sáng, màn hình đen.', handover: 'Chào bạn, mình thử khởi động lại nguồn nhé.' },
  'thanh-toan': { issue: 'Mình bị trừ tiền hai lần.', reply: 'Bạn cho mình xin mã đơn nhé.', followUp: 'Mã đơn DH1024.', handover: 'Chào bạn, mình kiểm tra hoàn tiền nhé.' },
  'bao-hanh': { issue: 'Tai nghe mới mua bị rè một bên.', reply: 'Bạn mua được bao lâu rồi ạ?', followUp: 'Mới hơn một tuần thôi.', handover: 'Chào bạn, hàng còn hạn đổi mới nhé.' },
  'khieu-nai': { issue: 'Đơn của mình giao trễ ba ngày.', reply: 'Mình xin lỗi bạn, để mình kiểm tra ngay.', followUp: 'Cần trước thứ Sáu.', handover: 'Chào bạn, mình đang gọi bên giao hàng.' },
};

// Mỗi cảnh: sau bao nhiêu mili giây thì sang nhịp tiếp theo
export const SCENE_DELAYS = {
  queue: [1500, 1500],
  chat: [1100, 1500],
  offline: [1300, 2000],
  transfer: [1500, 1500],
  rate: [900, 180, 180, 180, 180],
};
