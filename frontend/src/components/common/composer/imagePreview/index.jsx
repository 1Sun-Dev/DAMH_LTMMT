import { useEffect, useRef, useState } from 'react';

import { Button } from '~/components/ui/button';

/** Xem lại ảnh vừa dán hoặc vừa chụp trước khi gửi, để khỏi lỡ gửi nhầm thứ riêng tư. file = null là đóng. */
export default function ImagePreview({ file, onSend, onClose }) {
  const ref = useRef(null);
  const [url, setUrl] = useState('');

  useEffect(() => {
    if (!file) {
      ref.current.close();
      return undefined;
    }
    const link = URL.createObjectURL(file);
    setUrl(link);
    ref.current.showModal();
    return () => {
      setUrl(''); // không thì lần mở sau nháy ảnh cũ đã thu hồi
      URL.revokeObjectURL(link);
    };
  }, [file]);

  return (
    <dialog ref={ref} onClose={onClose} aria-labelledby="preview-title" className="m-auto max-h-dialog w-full max-w-2xl rounded-panel bg-surface p-6 text-fg shadow-menu backdrop:bg-canvas-dark/50">
      <h2 id="preview-title" className="text-card-title">Gửi ảnh này?</h2>
      {file && url && <img src={url} alt="Ảnh sắp gửi" className="mx-auto mt-4 max-h-menu max-w-full rounded-input border border-line object-contain" />}
      <div className="mt-6 flex justify-end gap-2">
        <Button variant="outline" onClick={onClose}>Bỏ</Button>
        <Button onClick={onSend}>Gửi</Button>
      </div>
    </dialog>
  );
}
