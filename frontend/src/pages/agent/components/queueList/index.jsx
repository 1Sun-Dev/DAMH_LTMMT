import ListSection from '~/pages/agent/components/listSection';
import PersonText from '~/pages/agent/components/personText';
import WaitMark from '~/pages/agent/components/waitMark';
import { useNow } from '~/pages/agent/hooks';

/** Khách chưa có người nhận, theo đúng thứ tự sẽ được nhận. Bấm vào ai là nhận và nhắn với người đó ngay. */
export default function QueueList({ items, paused, onPick }) {
  const now = useNow(30000);
  return (
    <ListSection title="Đang chờ" count={`${items.length} khách`} emptyText={items.length ? '' : 'Không ai phải chờ.'}>
      <ol>
        {items.map((item, index) => {
          const canPick = item.online && !paused;
          return (
            <li key={item.sessionId}>
              <button type="button" disabled={!canPick} onClick={() => onPick(item.sessionId)} className="flex w-full items-center gap-3 px-4 py-3 -outline-offset-2 enabled:hover:bg-hover">
                <span className="grid size-control shrink-0 place-items-center rounded-input border border-line-strong font-semibold">{index + 1}</span>
                <PersonText name={item.name} detail={item.issue} />
                <span className="flex shrink-0 flex-col items-end gap-1 text-tiny text-fg-muted">
                  <WaitMark since={item.since} now={now} />
                  {canPick && <span className="text-label font-semibold text-primary-deep">Nhắn ngay</span>}
                  {!item.online && <span>Mất kết nối</span>}
                </span>
              </button>
            </li>
          );
        })}
      </ol>
    </ListSection>
  );
}
