import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import Notice from '~/components/common/notice';
import RecordFilter from '~/pages/agent/components/managerDesk/recordSearch/recordFilter';
import RecordList from '~/pages/agent/components/managerDesk/recordSearch/recordList';
import RecordPane from '~/pages/agent/components/managerDesk/recordSearch/recordPane';
import { useChat } from '~/services/chatContext';
import { selectAgent } from '~/store/slices/agentSlice';
import { selectManager } from '~/store/slices/managerSlice';
import { cn } from '~/utils/cn';
import { getLastDays } from '~/utils/dateRange';

/** Mục "Tra cứu" của quản lý: tìm cuộc chat đã kết thúc rồi đọc lại. Điện thoại thì mở cuộc nào chiếm cả màn. */
export default function RecordSearch() {
  const { agents, departments, connected, notice } = useSelector(selectAgent);
  const { results, record } = useSelector(selectManager);
  const chat = useChat();

  useEffect(() => {
    chat.searchRecords(getLastDays(7));
    return chat.closeRecord;
  }, [chat]);

  return (
    <>
      <aside className={cn('flex min-w-0 flex-1 flex-col overflow-y-auto border-line md:w-column md:flex-none md:border-r', record && 'hidden md:flex')}>
        {!record && <Notice connected={connected} text={notice} />}
        <RecordFilter agents={agents} departments={departments} onSearch={chat.searchRecords} />
        {results && <RecordList results={results} openId={record?.id} onOpen={chat.openRecord} />}
      </aside>
      {record ? (
        <RecordPane key={record.id} record={record} connected={connected} notice={notice} onClose={chat.closeRecord} />
      ) : (
        <main className="hidden flex-1 flex-col items-center justify-center bg-canvas p-6 text-center md:flex">
          <h1 className="text-xl font-bold">Chọn một cuộc chat để đọc lại</h1>
          <p className="mt-1 text-fg-muted">Mỗi lần mở đọc đều được ghi vào nhật ký.</p>
        </main>
      )}
    </>
  );
}
