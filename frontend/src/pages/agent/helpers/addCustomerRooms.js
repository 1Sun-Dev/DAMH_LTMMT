/** Hai khách có thể trùng họ tên nên nhận ra nhau bằng tên đăng nhập. Phiên cũ chưa có tài khoản thì tính riêng từng phiên. */
const getCustomerId = (chat) => chat.customer ?? chat.sessionId;

/** Gắn vào mỗi cuộc chat danh sách mọi phòng mà khách đó đang nhắn (rooms), để biết ai nhắn nhiều phòng. */
export function addCustomerRooms(chats) {
  const roomsOf = new Map();
  chats.forEach((chat) => {
    const id = getCustomerId(chat);
    roomsOf.set(id, [...(roomsOf.get(id) ?? []), chat.department]);
  });
  return chats.map((chat) => ({ ...chat, rooms: roomsOf.get(getCustomerId(chat)) }));
}
