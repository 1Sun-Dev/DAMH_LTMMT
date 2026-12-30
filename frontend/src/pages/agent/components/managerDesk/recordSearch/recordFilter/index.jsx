import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import { getLastDays } from '~/utils/dateRange';

/** Điều kiện tìm. Để trống ô nào thì không xét ô đó. */
export default function RecordFilter({ agents, departments, onSearch }) {
  const week = getLastDays(7);
  const submit = (event) => {
    event.preventDefault();
    onSearch(Object.fromEntries(new FormData(event.currentTarget)));
  };

  return (
    <form role="search" onSubmit={submit} className="flex flex-col gap-3 border-b border-line p-4">
      <h1 className="text-card-title">Tra cứu cuộc chat</h1>
      <FormField id="record-text" name="text" label="Tên khách hoặc vấn đề" placeholder="Gõ không dấu cũng được" maxLength={100} />
      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        <FormField id="record-department" name="department" label="Phòng ban" as="select">
          <option value="">Mọi phòng</option>
          {departments.map((room) => <option key={room.id} value={room.id}>{room.name}</option>)}
        </FormField>
        <FormField id="record-agent" name="agent" label="Nhân viên" as="select">
          <option value="">Mọi người</option>
          {agents.map((agent) => <option key={agent.username} value={agent.username}>{agent.name}</option>)}
        </FormField>
        <FormField id="record-from" name="from" label="Từ ngày" type="date" defaultValue={week.from} required className="px-3 text-ui" />
        <FormField id="record-to" name="to" label="Đến ngày" type="date" defaultValue={week.to} required className="px-3 text-ui" />
      </div>
      <Button type="submit">Tìm</Button>
    </form>
  );
}
