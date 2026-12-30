/** Khung của một nhóm cài đặt. */
export default function SettingCard({ title, hint, children }) {
  return (
    <section className="rounded-tile border border-line p-5">
      <h2 className="text-card-title">{title}</h2>
      <p className="mt-1 text-ui text-fg-muted">{hint}</p>
      <div className="mt-4">{children}</div>
    </section>
  );
}
