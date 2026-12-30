import { useEffect } from 'react';
import { useSelector } from 'react-redux';

import { Button } from '~/components/ui/button';
import SettingCard from '~/pages/agent/components/managerDesk/settingsPanel/settingCard';
import { useChat } from '~/services/chatContext';
import { selectManager } from '~/store/slices/managerSlice';
import { formatDateTime } from '~/utils/formatDateTime';

/** Khách đang bị chặn. Nút chặn nằm ở khung xem chat và khung tra cứu, nơi quản lý thấy được khách đã nhắn gì. */
export default function BlockedCustomers() {
  const { blocked } = useSelector(selectManager);
  const chat = useChat();

  useEffect(() => {
    chat.loadBlocked();
  }, [chat]);

  return (
    <SettingCard title="Khách bị chặn" hint="Muốn chặn ai thì mở cuộc chat của khách đó ở mục Cuộc chat hoặc Tra cứu.">
      {blocked?.length === 0 && <p className="text-ui text-fg-muted">Chưa chặn ai.</p>}
      <ul className="divide-y divide-line">
        {blocked?.map((customer) => (
          <li key={customer.username} className="flex items-center gap-3 py-2">
            <div className="min-w-0 flex-1 [overflow-wrap:anywhere]">
              <p className="font-semibold">{customer.name} ({customer.username})</p>
              <p className="text-label text-fg-muted">{formatDateTime(customer.blockedAt)}: {customer.reason}</p>
            </div>
            <Button variant="outline" className="px-4" aria-label={`Bỏ chặn ${customer.name}`} onClick={() => chat.unblockCustomer(customer.username)}>Bỏ chặn</Button>
          </li>
        ))}
      </ul>
    </SettingCard>
  );
}
