import { useState } from 'react';

import FormField from '~/components/common/formField';
import { Button } from '~/components/ui/button';
import SettingCard from '~/pages/agent/components/managerDesk/settingsPanel/settingCard';
import { useChat } from '~/services/chatContext';

const DAYS = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']; // server đánh số 1 = thứ Hai

/** Giờ làm việc chung. Ngoài giờ khách được mời để lại lời nhắn. */
export default function HoursSettings({ hours }) {
  const chat = useChat();
  const [enabled, setEnabled] = useState(hours.enabled);
  const chosen = hours.days.split(',');

  const submit = (event) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    chat.saveHours({ enabled, days: form.getAll('day').join(','), open: form.get('open'), close: form.get('close') });
  };

  return (
    <SettingCard title="Giờ làm việc" hint="Ngoài giờ, khách được mời để lại lời nhắn. Ai trực thêm giờ thì vẫn nhận khách bình thường.">
      <form onSubmit={submit} className="flex flex-col gap-4">
        <label className="flex min-h-control items-center gap-3">
          <input type="checkbox" checked={enabled} onChange={(event) => setEnabled(event.target.checked)} className="size-5 accent-primary-deep" />
          Áp dụng giờ làm việc
        </label>
        <fieldset className="flex flex-wrap gap-2">
          <legend className="mb-2 text-ui font-semibold">Ngày làm việc</legend>
          {DAYS.map((label, index) => (
            <label key={label} className="flex min-h-control items-center gap-2 rounded-input border border-line-strong px-3 text-ui">
              <input type="checkbox" name="day" value={index + 1} defaultChecked={chosen.includes(String(index + 1))} className="size-4 accent-primary-deep" />
              {label}
            </label>
          ))}
        </fieldset>
        <div className="grid grid-cols-2 gap-3">
          <FormField id="hours-open" name="open" label="Mở cửa" type="time" defaultValue={hours.open} required />
          <FormField id="hours-close" name="close" label="Đóng cửa" type="time" defaultValue={hours.close} required />
        </div>
        <Button type="submit" className="self-start">Lưu giờ làm việc</Button>
      </form>
    </SettingCard>
  );
}
