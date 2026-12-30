/** Hàng số tổng quan. items = [{label, value}] */
export default function StatCards({ items }) {
  return (
    <dl className="grid grid-cols-2 gap-4 px-4 md:grid-cols-5">
      {items.map(({ label, value }) => (
        <div key={label} className="rounded-tile border border-line p-4">
          <dt className="text-label text-fg-muted">{label}</dt>
          <dd className="mt-1 text-card-title">{value}</dd>
        </div>
      ))}
    </dl>
  );
}
