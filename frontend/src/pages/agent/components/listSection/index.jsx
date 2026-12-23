/** Một nhóm trong cột danh sách: tiêu đề, số đếm, nội dung. */
export default function ListSection({ title, count, emptyText, children }) {
  return (
    <section className="pb-2">
      <div className="flex items-baseline justify-between px-4 pb-2 pt-5">
        <h2 className="font-semibold">{title}</h2>
        <span className="text-label text-fg-muted">{count}</span>
      </div>
      {emptyText && <p className="px-4 text-ui text-fg-muted">{emptyText}</p>}
      {children}
    </section>
  );
}
