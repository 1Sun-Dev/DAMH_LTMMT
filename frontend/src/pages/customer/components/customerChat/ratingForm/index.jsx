import { useState } from 'react';
import { StarIcon as StarOutline } from '@heroicons/react/24/outline';
import { StarIcon } from '@heroicons/react/24/solid';

import { Button } from '~/components/ui/button';
import { STAR_WORDS } from '~/pages/customer/constants';
import { useChat } from '~/services/chatContext';

/** Chấm sao sau khi phiên kết thúc, mỗi phiên một lần. */
export default function RatingForm({ rating }) {
  const chat = useChat();
  const [stars, setStars] = useState(0);
  const [comment, setComment] = useState('');
  const done = rating > 0;
  const shown = done ? rating : stars;
  const canSend = !done && stars > 0;

  return (
    <section className="flex flex-col items-center gap-3 border-t border-line p-5 text-center">
      <h2 className="text-card-title">{done ? 'Cảm ơn bạn đã đánh giá' : 'Bạn thấy lần hỗ trợ này thế nào?'}</h2>
      <div className="flex">
        {STAR_WORDS.slice(1).map((word, index) => {
          const value = index + 1;
          const Star = value <= shown ? StarIcon : StarOutline;
          return (
            <button key={value} type="button" disabled={done} aria-label={`${value} sao, ${word}`} aria-pressed={value === shown} onClick={() => setStars(value)} className="grid size-control place-items-center rounded-pill text-primary-deep enabled:hover:bg-hover">
              <Star className="size-8" aria-hidden="true" />
            </button>
          );
        })}
      </div>
      <p className="text-ui text-fg-muted">{STAR_WORDS[shown]}</p>
      {canSend && (
        <textarea rows={2} maxLength={300} value={comment} onChange={(event) => setComment(event.target.value)} aria-label="Góp ý thêm" placeholder="Góp ý thêm (không bắt buộc)" className="w-full max-w-entry rounded-input border border-line-strong px-4 py-2 placeholder:text-fg-muted" />
      )}
      <div className="flex flex-wrap justify-center gap-2">
        {canSend && <Button onClick={() => chat.rate(stars, comment)}>Gửi đánh giá</Button>}
        <Button variant="outline" onClick={chat.startNew}>Bắt đầu phiên mới</Button>
      </div>
    </section>
  );
}
