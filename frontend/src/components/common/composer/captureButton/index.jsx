import { CameraIcon } from '@heroicons/react/24/outline';

import { Button } from '~/components/ui/button';
import { canCaptureScreen, captureScreen } from '~/services/captureScreen';

/** Chụp màn hình: trình duyệt hỏi chọn cửa sổ nào, chụp xong thì onCapture(file). Nơi không chụp được thì không hiện. */
export default function CaptureButton({ onCapture }) {
  if (!canCaptureScreen()) return null;

  const capture = async () => {
    const file = await captureScreen();
    if (file) onCapture(file);
  };

  return (
    <Button variant="ghost" size="icon" aria-label="Chụp màn hình" title="Chụp màn hình" onClick={capture}>
      <CameraIcon className="size-5" aria-hidden="true" />
    </Button>
  );
}
