import { cn } from '~/utils/cn';

/** Bảng số liệu, hẹp quá thì cuộn ngang. columns = [{label, render}], rows cần có khoá do getKey trả về. */
export default function DataTable({ caption, columns, rows, getKey, className }) {
  return (
    <div className={cn('overflow-auto', className)} tabIndex={0} role="region" aria-label={caption}>
      <table className="w-full whitespace-nowrap text-left text-label">
        <thead className="sticky top-0 bg-surface text-fg-muted">
          <tr>{columns.map(({ label }) => <th key={label} scope="col" className="px-4 py-2 font-semibold">{label}</th>)}</tr>
        </thead>
        <tbody className="divide-y divide-line tabular-nums">
          {rows.map((row, index) => (
            <tr key={getKey(row, index)}>{columns.map(({ label, render }) => <td key={label} className="px-4 py-2">{render(row)}</td>)}</tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
