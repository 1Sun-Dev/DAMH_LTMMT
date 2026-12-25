import ListSection from '~/pages/agent/components/listSection';
import DataTable from '~/pages/agent/components/managerDesk/networkPanel/dataTable';
import { OPCODES } from '~/pages/agent/constants/opcodes';
import { formatClock } from '~/pages/agent/helpers';

const COLUMNS = [
  { label: 'Giờ', render: (row) => formatClock(row.ts) },
  { label: 'Kết nối', render: (row) => row.conn },
  { label: 'Chiều', render: (row) => (row.incoming ? 'Nhận vào' : 'Gửi ra') },
  { label: 'Loại', render: (row) => OPCODES[row.opcode] ?? row.opcode },
  { label: 'FIN', render: (row) => (row.fin ? 1 : 0) },
  { label: 'Mask', render: (row) => (row.masked ? 1 : 0) },
  { label: 'Độ dài', render: (row) => `${row.length} byte` },
];

/** 100 frame gần nhất. Server chỉ gửi phần đầu của frame, không có nội dung tin nhắn. */
export default function FrameTable({ frames }) {
  return (
    <ListSection title="Frame gần nhất" count={frames.length}>
      <DataTable caption="Frame gần nhất" columns={COLUMNS} rows={frames} getKey={(row, index) => index} className="max-h-menu" />
    </ListSection>
  );
}
