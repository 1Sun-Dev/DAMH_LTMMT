import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';

/** Thêm nhân viên. Tạo xong thì cha đổi key nên form tự trống lại; server báo lỗi thì chữ đã gõ vẫn còn. */
export default function StaffForm({ departments, onCreate }) {
  const submit = (event) => {
    event.preventDefault();
    const { name, username, password, department } = Object.fromEntries(new FormData(event.currentTarget));
    onCreate({ name: name.trim(), username: username.trim(), password, department });
  };

  return (
    <form onSubmit={submit} className="mx-4 mt-5 flex flex-col gap-4 rounded-tile bg-canvas p-5 lg:mx-0">
      <h2 className="font-semibold">Thêm nhân viên</h2>
      <FormField id="staff-name" name="name" label="Họ tên" maxLength={50} autoComplete="off" required />
      <FormField id="staff-username" name="username" label="Tên đăng nhập" placeholder="3 đến 30 ký tự thường" pattern="[a-z0-9_.]{3,30}" title="3 đến 30 ký tự: a-z, 0-9, dấu _ hoặc dấu chấm" autoComplete="off" required />
      <FormField id="staff-password" name="password" label="Mật khẩu" type="password" placeholder="Ít nhất 8 ký tự" minLength={8} maxLength={200} autoComplete="new-password" required />
      <FormField id="staff-department" name="department" label="Phòng ban" as="select">
        {departments.map((department) => <option key={department.id} value={department.id}>{department.name}</option>)}
      </FormField>
      <Button type="submit">Thêm nhân viên</Button>
    </form>
  );
}
