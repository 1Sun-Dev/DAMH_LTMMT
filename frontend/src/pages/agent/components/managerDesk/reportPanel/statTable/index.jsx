import DataTable from '~/pages/agent/components/managerDesk/dataTable';
import { formatAverage, formatShare, formatStars } from '~/pages/agent/helpers';

const NAME = { label: 'Tên', render: (row) => row.name };
const TOTAL = { label: 'Cuộc chat', render: (row) => row.total };
const REPLY = { label: 'Trả lời câu đầu sau', render: (row) => formatAverage(row.avgReplyMs) };
const STARS = { label: 'Điểm sao (lượt)', render: (row) => formatStars(row.ratingAvg, row.ratingCount) };
const ROOM_COLUMNS = [
  NAME,
  TOTAL,
  { label: 'Được tiếp', render: (row) => row.served },
  { label: 'Bỏ hàng', render: (row) => formatShare(row.missed, row.total) },
  { label: 'Để lời nhắn', render: (row) => row.noted },
  { label: 'Chờ trung bình', render: (row) => formatAverage(row.avgWaitMs) },
  REPLY,
  STARS,
];
/** Khách bỏ hàng thì chưa thuộc về nhân viên nào, nên bảng nhân viên không có các cột đó. */
const AGENT_COLUMNS = [NAME, TOTAL, REPLY, STARS];

export default function StatTable({ title = 'Số liệu từng ngày', rows, byAgent }) {
  return (
    <section>
      <h2 className="px-4 pb-2 font-semibold">{title}</h2>
      <DataTable caption={title} columns={byAgent ? AGENT_COLUMNS : ROOM_COLUMNS} rows={rows} getKey={(row) => row.id} />
    </section>
  );
}
