import ListSection from '~/pages/agent/components/listSection';
import PersonText from '~/pages/agent/components/personText';
import { getRecordOutcome } from '~/pages/agent/helpers';
import { cn } from '~/utils/cn';
import { formatDateTime } from '~/utils/formatDateTime';

/** Kết quả tìm, mới trước cũ sau. */
export default function RecordList({ results, openId, onOpen }) {
  const { total, items } = results;
  return (
    <ListSection title="Kết quả" count={`${total} cuộc`} emptyText={total ? '' : 'Không có cuộc nào khớp.'}>
      <ul>
        {items.map((item) => (
          <li key={item.id}>
            <button type="button" aria-pressed={item.id === openId} onClick={() => onOpen(item.id)} className={cn('flex w-full items-center gap-3 px-4 py-3 -outline-offset-2', item.id === openId ? 'bg-primary-soft' : 'hover:bg-hover')}>
              <PersonText name={item.customerName} detail={`${item.departmentName}, ${getRecordOutcome(item)}`} />
              <span className="flex shrink-0 flex-col items-end gap-1 text-tiny text-fg-muted">
                {formatDateTime(item.createdAt)}
                {item.rating > 0 && <span className="font-semibold text-heading">{item.rating} sao</span>}
              </span>
            </button>
          </li>
        ))}
      </ul>
      {total > items.length && <p className="px-4 py-3 text-label text-fg-muted">Đang hiện {items.length} cuộc mới nhất. Lọc hẹp lại để thấy các cuộc khác.</p>}
    </ListSection>
  );
}
