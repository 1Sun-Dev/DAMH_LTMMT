import ListSection from '~/pages/agent/components/listSection';
import { formatDateTime } from '~/utils/formatDateTime';

/** Đánh giá mới nhất của khách trong khoảng ngày, kèm lời góp ý nếu có. */
export default function CommentList({ comments }) {
  return (
    <ListSection title="Đánh giá của khách" count={`${comments.length} mới nhất`} emptyText={comments.length ? '' : 'Chưa có đánh giá nào.'}>
      <ul className="grid gap-3 px-4 lg:grid-cols-2">
        {comments.map((item) => (
          <li key={item.id} className="rounded-tile border border-line p-4">
            <p className="font-semibold">{item.rating} sao cho {item.agentName}</p>
            <p className="text-label text-fg-muted">{item.customerName}, {formatDateTime(item.endedAt)}</p>
            {item.ratingComment && <p className="mt-2 text-ui [overflow-wrap:anywhere]">{item.ratingComment}</p>}
          </li>
        ))}
      </ul>
    </ListSection>
  );
}
