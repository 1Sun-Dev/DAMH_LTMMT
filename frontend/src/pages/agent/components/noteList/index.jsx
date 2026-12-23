import { Button } from '~/components/ui/button';
import ListSection from '~/pages/agent/components/listSection';
import { getDepartmentName } from '~/pages/agent/helpers';
import { formatDateTime } from '~/utils/formatDateTime';

/** Lời nhắn khách để lại khi không ai trực. Liên hệ xong thì bấm "Đã xử lý". */
export default function NoteList({ notes, departments, onDone, title = 'Lời nhắn' }) {
  return (
    <ListSection title={title} count={`${notes.length} chưa xử lý`} emptyText={notes.length ? '' : 'Không còn lời nhắn nào.'}>
      <ul className="grid gap-3 px-4">
        {notes.map((note) => (
          <li key={note.id} className="rounded-tile border border-line p-4">
            <p className="font-semibold">{note.name}</p>
            <p className="text-label text-fg-muted">{getDepartmentName(departments, note.department)}, {formatDateTime(note.ts)}</p>
            <p className="mt-2 text-ui text-fg-muted [overflow-wrap:anywhere]">{note.issue}</p>
            <p className="mt-1 whitespace-pre-wrap [overflow-wrap:anywhere]">{note.text}</p>
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
              <span className="min-w-0 text-ui font-semibold [overflow-wrap:anywhere]">Liên hệ: {note.contact}</span>
              <Button variant="outline" className="px-4" onClick={() => onDone(note.id)}>Đã xử lý</Button>
            </div>
          </li>
        ))}
      </ul>
    </ListSection>
  );
}
