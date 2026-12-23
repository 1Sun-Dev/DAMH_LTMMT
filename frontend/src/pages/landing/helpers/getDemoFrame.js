import { DEMO_AGENTS } from '~/pages/landing/constants/demoScripts';

const [FIRST_AGENT, SECOND_AGENT] = DEMO_AGENTS;
const own = (id, text, extra) => ({ id, text, own: true, ...extra });
const from = (name, id, text) => ({ id, text, name, own: false });

/**
 * Khung chat mẫu trông thế nào ở nhịp thứ step của một cảnh.
 * Mỗi lúc chỉ giữ vài tin gần nhất để vừa khung trên điện thoại, không có tin nào bị cắt nửa.
 */
export function getDemoFrame(scene, step, script) {
  const issue = own('issue', script.issue);
  const reply = from(FIRST_AGENT, 'reply', script.reply);
  const followUp = own('followUp', script.followUp);

  if (scene === 'queue') return { agent: null, status: 'Đang chờ nhân viên', ticket: 3 - step, messages: [] };
  if (scene === 'chat') {
    return { agent: FIRST_AGENT, status: 'Đang online', typing: step === 1, messages: step >= 2 ? [issue, reply] : [issue] };
  }
  if (scene === 'offline') {
    const offline = step < 2;
    const sent = { ...followUp, pending: offline };
    return { agent: FIRST_AGENT, status: offline ? 'Mất kết nối' : 'Đang online', offline, messages: step >= 1 ? [reply, sent] : [issue, reply] };
  }
  if (scene === 'transfer') {
    const messages = step >= 2 ? [followUp] : [reply, followUp];
    if (step >= 1) messages.push({ id: 'moved', system: true, text: `Đã chuyển sang ${SECOND_AGENT}` });
    if (step >= 2) messages.push(from(SECOND_AGENT, 'handover', script.handover));
    return { agent: step >= 1 ? SECOND_AGENT : FIRST_AGENT, status: 'Đang online', messages };
  }
  return { agent: SECOND_AGENT, status: 'Đã kết thúc', stars: step, messages: [from(SECOND_AGENT, 'bye', 'Cảm ơn bạn đã liên hệ!')] };
}
