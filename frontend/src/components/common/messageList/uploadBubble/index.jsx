import { Button } from '~/components/ui/button';
import { useChat } from '~/services/chatContext';
import { formatBytes } from '~/utils/mediaRules';

/** Ảnh/video đang gửi: tên file, phần trăm đã tải lên; lỗi thì cho Gửi lại hoặc Bỏ. */
export default function UploadBubble({ upload }) {
  const chat = useChat();
  const label = upload.kind === 'video' ? 'Video' : 'Ảnh';

  return (
    <div className="mt-1 flex max-w-bubble flex-col gap-1 self-end rounded-bubble border border-dashed border-primary-deep bg-surface px-4 py-2">
      <span className="break-words [overflow-wrap:anywhere]">{label}: {upload.name} · {formatBytes(upload.size)}</span>
      {!upload.error && (
        <>
          <progress value={upload.progress} max={100} aria-label={`Đã gửi ${upload.progress}%`} className="h-1 w-full" />
          <span className="self-end text-tiny text-fg-muted">đang gửi {upload.progress}%</span>
        </>
      )}
      {upload.error && (
        <>
          <span role="alert" className="text-label text-danger">{upload.error}</span>
          <span className="flex justify-end gap-2">
            <Button variant="ghost" className="h-8 px-3" onClick={() => chat.dismissUpload(upload.cid)}>Bỏ</Button>
            <Button variant="outline" className="h-8 px-3" onClick={() => chat.retryUpload(upload.cid)}>Gửi lại</Button>
          </span>
        </>
      )}
    </div>
  );
}
