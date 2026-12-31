import { useSelector } from 'react-redux';

import BlockedCustomers from '~/pages/agent/components/managerDesk/settingsPanel/blockedCustomers';
import DepartmentSettings from '~/pages/agent/components/managerDesk/settingsPanel/departmentSettings';
import FaqSettings from '~/pages/agent/components/managerDesk/settingsPanel/faqSettings';
import HoursSettings from '~/pages/agent/components/managerDesk/settingsPanel/hoursSettings';
import TemplateSettings from '~/pages/agent/components/managerDesk/settingsPanel/templateSettings';
import { selectAgent } from '~/store/slices/agentSlice';
import { selectManager } from '~/store/slices/managerSlice';

/** Mục "Cài đặt". Lưu xong thì key đổi nên form tự trống lại; server báo lỗi thì chữ đã gõ vẫn còn. */
export default function SettingsPanel({ onAsk }) {
  const { departments, templates } = useSelector(selectAgent);
  const { hours, saved, faqs } = useSelector(selectManager);
  return (
    <div className="mt-6 grid grid-cols-1 items-start gap-6 px-4 lg:grid-cols-2">
      <DepartmentSettings key={`department-${saved.department}`} departments={departments} />
      <TemplateSettings key={`template-${saved.template}`} templates={templates} onAsk={onAsk} />
      <FaqSettings key={`faq-${saved.faq}`} faqs={faqs} onAsk={onAsk} />
      {hours && <HoursSettings key={`hours-${saved.hours}`} hours={hours} />}
      <BlockedCustomers />
    </div>
  );
}
