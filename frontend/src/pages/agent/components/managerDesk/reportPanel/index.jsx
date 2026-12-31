import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import CommentList from '~/pages/agent/components/managerDesk/reportPanel/commentList';
import DayChart from '~/pages/agent/components/managerDesk/reportPanel/dayChart';
import StatTable from '~/pages/agent/components/managerDesk/reportPanel/statTable';
import StatCards from '~/pages/agent/components/managerDesk/statCards';
import { formatAverage, formatShare, formatStars, reportToCsv } from '~/pages/agent/helpers';
import { useChat } from '~/services/chatContext';
import { selectManager } from '~/store/slices/managerSlice';
import { formatDay, getLastDays } from '~/utils/dateRange';
import { downloadText } from '~/utils/downloadText';

const PRESETS = [7, 30];

/** Mục "Báo cáo": phục vụ thế nào trong một khoảng ngày. Server tính lại mỗi lần bấm. */
export default function ReportPanel() {
  const { report } = useSelector(selectManager);
  const chat = useChat();

  useEffect(() => {
    const week = getLastDays(7);
    chat.loadReport(week.from, week.to);
  }, [chat]);

  const loadLast = (days) => {
    const { from, to } = getLastDays(days);
    chat.loadReport(from, to);
  };
  const submit = (event) => {
    event.preventDefault();
    const { from, to } = Object.fromEntries(new FormData(event.currentTarget));
    chat.loadReport(from, to);
  };

  if (!report) return <p className="px-4 py-6 text-fg-muted">Đang tính báo cáo…</p>;

  const { total, days, departments, agents, comments, from, to } = report;
  const cards = [
    { label: 'Cuộc chat', value: total.total },
    { label: 'Khách bỏ hàng', value: formatShare(total.missed, total.total) },
    { label: 'Chờ trung bình', value: formatAverage(total.avgWaitMs) },
    { label: 'Trả lời câu đầu sau', value: formatAverage(total.avgReplyMs) },
    { label: 'Xử lý trung bình', value: formatAverage(total.avgHandleMs) },
    { label: 'Bị nhắc trả lời', value: total.reminders },
    { label: 'Điểm sao (lượt)', value: formatStars(total.ratingAvg, total.ratingCount) },
  ];

  return (
    <div className="mt-6 flex flex-col gap-6">
      {/* key: bấm "7 ngày qua" thì hai ô ngày cũng đổi theo */}
      <form key={`${from}${to}`} onSubmit={submit} className="flex flex-wrap items-end gap-3 px-4">
        {PRESETS.map((count) => <Button key={count} variant="outline" onClick={() => loadLast(count)}>{count} ngày qua</Button>)}
        <FormField id="report-from" name="from" label="Từ ngày" type="date" defaultValue={from} required />
        <FormField id="report-to" name="to" label="Đến ngày" type="date" defaultValue={to} required />
        <Button type="submit">Xem</Button>
        <Button variant="outline" onClick={() => downloadText(`bao-cao-${from}-den-${to}.csv`, reportToCsv(report))}>Xuất CSV</Button>
      </form>
      <StatCards items={cards} />
      <div className="px-4"><DayChart days={days} /></div>
      <StatTable title="Theo phòng ban" rows={departments} />
      <StatTable title="Theo nhân viên" rows={agents} byAgent />
      <CommentList comments={comments} />
      <details className="px-4">
        <summary className="min-h-control cursor-pointer font-semibold">Số liệu từng ngày</summary>
        <StatTable rows={days.map((day) => ({ ...day, name: formatDay(day.name) }))} />
      </details>
    </div>
  );
}
