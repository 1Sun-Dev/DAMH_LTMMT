import { useEffect, useRef } from 'react';

import { Button } from '~/components/ui/button';

/** Hộp hỏi lại trước thao tác không hoàn tác được. ask = {title, body, action, onOk} hoặc null. */
export default function ConfirmDialog({ ask, onClose }) {
  const ref = useRef(null);

  useEffect(() => {
    if (ask) ref.current.showModal();
    else ref.current.close();
  }, [ask]);

  const confirm = () => {
    ask.onOk();
    onClose();
  };

  return (
    <dialog ref={ref} onClose={onClose} aria-labelledby="confirm-title" className="m-auto w-full max-w-sm rounded-panel bg-surface p-6 text-fg shadow-menu backdrop:bg-canvas-dark/50">
      {ask && (
        <>
          <h2 id="confirm-title" className="text-card-title">{ask.title}</h2>
          <p className="mt-2 text-ui text-fg-muted">{ask.body}</p>
          <div className="mt-6 flex justify-end gap-2">
            <Button variant="outline" onClick={onClose}>Ở lại</Button>
            <Button variant="destructive" onClick={confirm}>{ask.action}</Button>
          </div>
        </>
      )}
    </dialog>
  );
}
