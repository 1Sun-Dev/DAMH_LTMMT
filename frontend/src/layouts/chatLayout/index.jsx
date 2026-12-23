/** Khung chat dùng chung hai vai: đầu trang, dải thông báo, danh sách tin, ô nhập. */
export function ChatPane({ title, subtitle, leading, actions, children }) {
  return (
    <main className="flex min-w-0 flex-1 flex-col">
      <header className="relative flex min-h-header items-center gap-2 border-b border-line px-3 py-2 md:gap-3 md:px-5">
        {leading}
        <div className="min-w-0 flex-1">
          <h1 className="truncate text-card-title">{title}</h1>
          <p className="truncate text-label text-fg-muted" title={subtitle}>{subtitle}</p>
        </div>
        {actions}
      </header>
      {children}
    </main>
  );
}

/** Cả màn hình: các cột nằm ngang, trang không cuộn, chỉ từng cột cuộn. */
export default function ChatLayout({ children }) {
  return <div className="flex h-dvh overflow-hidden bg-surface">{children}</div>;
}
