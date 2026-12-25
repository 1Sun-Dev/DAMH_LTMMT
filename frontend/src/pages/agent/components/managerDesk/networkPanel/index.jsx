import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import ConnectionTable from '~/pages/agent/components/managerDesk/networkPanel/connectionTable';
import FrameTable from '~/pages/agent/components/managerDesk/networkPanel/frameTable';
import StatCards from '~/pages/agent/components/managerDesk/networkPanel/statCards';
import TrafficChart from '~/pages/agent/components/managerDesk/networkPanel/trafficChart';
import { formatBytes, formatDuration } from '~/pages/agent/helpers';
import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';

/** Mục "Mạng" của quản lý: server gửi số liệu mỗi giây trong lúc mục này đang mở. */
export default function NetworkPanel() {
  const { network } = useSelector(selectAgent);
  const chat = useChat();

  useEffect(() => {
    chat.startMonitor();
    return chat.stopMonitor;
  }, [chat]);

  if (!network) return <p className="px-4 py-6 text-fg-muted">Đang lấy số liệu…</p>;

  const { server, history, connections, frames, ts } = network;
  const max = Math.max(1, ...history.flatMap((point) => [point.in, point.out]));
  const stats = [
    { label: 'Kết nối', value: server.connections },
    { label: 'Luồng Java', value: server.threads },
    { label: 'Đã nhận', value: formatBytes(server.bytesIn) },
    { label: 'Đã gửi', value: formatBytes(server.bytesOut) },
    { label: 'Đã chạy', value: formatDuration(ts - server.startedAt) },
  ];

  return (
    <div className="mt-6 flex flex-col gap-6">
      <StatCards items={stats} />
      <div className="grid gap-4 px-4 lg:grid-cols-2">
        <TrafficChart title="Nhận vào" points={history.map((point) => ({ ts: point.ts, value: point.in }))} max={max} />
        <TrafficChart title="Gửi ra" points={history.map((point) => ({ ts: point.ts, value: point.out }))} max={max} />
      </div>
      <ConnectionTable connections={connections} now={ts} />
      <FrameTable frames={frames} />
    </div>
  );
}
