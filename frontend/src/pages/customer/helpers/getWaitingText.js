/**
 * Lời trấn an khách đang chờ. Không nói khách đứng thứ mấy, vì con số dễ làm khách sốt ruột.
 * Phòng chưa có ai trực thì nói thật, không hứa là sắp có người vào.
 */
export function getWaitingText({ position, departmentName, deptOnline }) {
  if (!deptOnline) {
    return {
      title: 'Bạn cứ để lại câu hỏi ở đây nhé',
      body: `Phòng ${departmentName} hiện chưa có nhân viên trực. Có người vào ca sẽ đọc và trả lời bạn.`,
    };
  }
  return {
    title: position === 1 ? 'Sắp tới lượt bạn rồi' : 'Bạn chờ chúng tôi một chút nhé',
    body: `Nhân viên phòng ${departmentName} đang hỗ trợ khách khác, xong là vào với bạn ngay. Bạn cứ nhắn trước chi tiết để được giúp nhanh hơn.`,
  };
}
