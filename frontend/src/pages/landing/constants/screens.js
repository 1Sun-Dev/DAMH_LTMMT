// Mỗi mục là một màn, theo đúng thứ tự lướt. Có "scene" thì khung chat mẫu diễn cảnh đó.
export const SCREENS = [
  { id: 'doors', name: 'Chọn phòng' },
  {
    id: 'queue', name: 'Lấy số', scene: 'queue',
    title: 'Lấy số, biết ngay còn mấy người',
    body: 'Mỗi phòng một hàng riêng. Có người xong là số của bạn tự giảm.',
    points: ['Nhắn trước chi tiết trong lúc chờ', 'Rớt mạng dưới 3 phút vẫn giữ chỗ'],
  },
  {
    id: 'chat', name: 'Chat trực tiếp', scene: 'chat',
    title: 'Nói chuyện với người thật',
    body: 'Hệ thống chỉ giao mỗi nhân viên tối đa 3 khách một lúc, nên bạn không bị bỏ quên.',
    points: ['Thấy khi nhân viên đang gõ', 'Tải lại trang, cuộc chat vẫn còn'],
  },
  {
    id: 'offline', name: 'Rớt mạng', scene: 'offline',
    title: 'Rớt mạng, tin nhắn không rớt',
    body: 'Tin chưa gửi được sẽ nằm chờ. Có mạng lại là tự gửi tiếp.',
    points: ['Tự nối lại, không cần bấm gì', 'Đúng thứ tự, không gửi trùng'],
  },
  {
    id: 'transfer', name: 'Chuyển người', scene: 'transfer',
    title: 'Đổi người, khỏi kể lại từ đầu',
    body: 'Nhân viên chuyển bạn sang đồng nghiệp rành hơn, ngay trong cuộc chat.',
    points: ['Người mới đọc được toàn bộ tin cũ', 'Nhân viên rớt mạng, bạn lên đầu hàng'],
  },
  { id: 'path', name: 'Đường đi của tin nhắn', dark: true },
  {
    id: 'rate', name: 'Chấm sao', scene: 'rate', closing: true,
    title: 'Xong việc, chấm sao',
    body: 'Đánh giá người vừa hỗ trợ bạn. Còn bây giờ, bạn cần hỏi gì?',
    points: [],
  },
];

export const MESSAGE_PATH = [
  { title: 'Trình duyệt', body: 'Giữ tin lại cho tới khi server báo đã nhận.' },
  { title: 'WebSocket', body: 'Server Java tự viết theo RFC 6455.' },
  { title: 'Kiểm tra quyền', body: 'Chỉ gửi được vào cuộc chat của mình.' },
  { title: 'Nhân viên', body: 'Tới đúng người đang phụ trách bạn.' },
];

export const GUARDS = ['Bấm Thoát là phiên mất hiệu lực ngay', 'Bỏ không 24 giờ thì phiên tự hết hạn', 'Gửi dồn dập hay dò mật khẩu đều bị chặn'];
