import ListSection from '~/pages/agent/components/listSection';
import PersonText from '~/pages/agent/components/personText';
import { useNow } from '~/pages/agent/hooks';
import { formatWait } from '~/utils/formatWait';

/** Khách chưa có người nhận, theo đúng số thứ tự khách đang thấy. */
export default function QueueList({ items, title = 'Đang chờ' }) {
  const now = useNow(30000);
  return (
    <ListSection title={title} count={`${items.length} khách`} emptyText={items.length ? '' : 'Không ai phải chờ.'}>
      <ol>
        {items.map((item, index) => (
          <li key={item.sessionId} className="flex items-center gap-3 px-4 py-3">
            <span className="grid size-control shrink-0 place-items-center rounded-input border border-line-strong font-semibold">{index + 1}</span>
            <PersonText name={item.name} detail={item.issue} />
            <span className="shrink-0 text-tiny text-fg-muted">{formatWait(item.since, now)}</span>
          </li>
        ))}
      </ol>
    </ListSection>
  );
}
