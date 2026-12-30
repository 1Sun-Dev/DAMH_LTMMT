import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';

const read = (event) => {
  event.preventDefault();
  return Object.fromEntries(new FormData(event.currentTarget));
};

/** Sửa tên, phòng ban và đặt lại mật khẩu. Lưu xong thì cha đổi key nên form tự đóng; server báo lỗi thì chữ vẫn còn. */
export default function StaffEditor({ agent, departments }) {
  const chat = useChat();
  const { username } = agent;
  const rooms = departments.filter((room) => !room.hidden || room.id === agent.department);

  const saveInfo = (event) => {
    const { name, department } = read(event);
    chat.updateAgent({ username, name: name.trim(), department });
  };
  const resetPassword = (event) => chat.resetAgentPassword(username, read(event).password);

  return (
    <div className="mt-3 grid gap-4 rounded-tile bg-canvas p-4 md:grid-cols-2">
      <form onSubmit={saveInfo} className="flex flex-col gap-3">
        <FormField id={`name-${username}`} name="name" label="Họ tên" defaultValue={agent.name} maxLength={50} autoComplete="off" required />
        <FormField id={`department-${username}`} name="department" label="Phòng ban" as="select" defaultValue={agent.department}>
          {rooms.map((room) => <option key={room.id} value={room.id}>{room.name}</option>)}
        </FormField>
        <p className="text-label text-fg-muted">Chuyển phòng thì khách đang chat vẫn do người này tiếp cho xong.</p>
        <Button type="submit" className="self-start">Lưu thông tin</Button>
      </form>
      <form onSubmit={resetPassword} className="flex flex-col gap-3">
        <FormField id={`password-${username}`} name="password" label="Mật khẩu tạm" type="password" placeholder="Ít nhất 8 ký tự" minLength={8} maxLength={200} autoComplete="new-password" required />
        <p className="text-label text-fg-muted">Người này bị đăng xuất ngay, khách đang chat về đầu hàng đợi. Đăng nhập bằng mật khẩu tạm xong phải tự đổi mật khẩu mới.</p>
        <Button type="submit" variant="outline" className="self-start">Đặt lại mật khẩu</Button>
      </form>
    </div>
  );
}
