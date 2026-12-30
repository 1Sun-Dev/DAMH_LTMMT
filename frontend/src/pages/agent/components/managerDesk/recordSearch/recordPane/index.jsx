import { ArrowLeftIcon } from '@heroicons/react/24/outline';
import { useState } from 'react';

import ChatBody from '~/components/common/chatBody';
import Notice from '~/components/common/notice';
import SearchButton from '~/components/common/searchButton';
import { Button } from '~/components/ui/button';
import { ChatPane } from '~/layouts/chatLayout';
import BlockButton from '~/pages/agent/components/managerDesk/blockButton';
import { getRecordOutcome } from '~/pages/agent/helpers';

/** Đọc lại một cuộc chat đã kết thúc, kèm đánh giá của khách. Chỉ đọc, không thao tác được trên tin. */
export default function RecordPane({ record, connected, notice, onClose }) {
  const [searching, setSearching] = useState(false);
  const { customer, customerName, departmentName, rating, ratingComment } = record;

  const leading = (
    <Button variant="ghost" size="icon" aria-label="Về danh sách" className="md:hidden" onClick={onClose}>
      <ArrowLeftIcon className="size-5" aria-hidden="true" />
    </Button>
  );
  const actions = (
    <>
      <SearchButton searching={searching} onToggle={() => setSearching(!searching)} />
      {customer && <BlockButton username={customer} name={customerName} />}
      <Button variant="outline" className="hidden px-4 md:inline-flex" onClick={onClose}>Đóng</Button>
    </>
  );

  return (
    <ChatPane title={customerName} subtitle={`${departmentName}, ${getRecordOutcome(record)}`} leading={leading} actions={actions}>
      <Notice connected={connected} text={notice} />
      <ChatBody session={record} mine="agent" closed searching={searching} onSearchEnd={() => setSearching(false)}>
        <p className="border-t border-line px-5 py-3 text-center text-ui text-fg-muted [overflow-wrap:anywhere]">
          {rating > 0 ? `Khách chấm ${rating} sao${ratingComment ? `: “${ratingComment}”` : ''}` : 'Khách không để lại đánh giá.'}
        </p>
      </ChatBody>
    </ChatPane>
  );
}
