import ListSection from '~/pages/agent/components/listSection';
import DataTable from '~/pages/agent/components/managerDesk/networkPanel/dataTable';
import { formatBytes, formatDuration, formatRtt, formatWho } from '~/pages/agent/helpers';

/** Mỗi dòng là một kết nối WebSocket đang mở. now = giờ của server, để tính đã nối bao lâu. */
export default function ConnectionTable({ connections, now }) {
  const columns = [
    { label: 'Số', render: (row) => row.id },
    { label: 'Ai', render: formatWho },
    { label: 'IP và cổng', render: (row) => row.remote },
    { label: 'RTT', render: (row) => formatRtt(row.rttMs) },
    { label: 'Đã nối', render: (row) => formatDuration(now - row.since) },
    { label: 'Nhận vào', render: (row) => `${row.framesIn} frame, ${formatBytes(row.bytesIn)}` },
    { label: 'Gửi ra', render: (row) => `${row.framesOut} frame, ${formatBytes(row.bytesOut)}` },
    { label: 'Chờ gửi', render: (row) => row.queue },
  ];
  const rows = [...connections].sort((a, b) => a.id - b.id);

  return (
    <ListSection title="Kết nối đang mở" count={rows.length}>
      <DataTable caption="Kết nối đang mở" columns={columns} rows={rows} getKey={(row) => row.id} />
    </ListSection>
  );
}
