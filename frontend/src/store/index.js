import { configureStore } from '@reduxjs/toolkit';

import { loadOutbox } from '~/services/outbox';
import agentReducer, { initialState as agentInitial } from '~/store/slices/agentSlice';
import managerReducer from '~/store/slices/managerSlice';
import customerReducer, { initialState as customerInitial } from '~/store/slices/customerSlice';
import { readDepartmentId } from '~/utils/routes';
import { AGENT_OUTBOX, CUSTOMER_OUTBOX } from '~/utils/storageKeys';

/** Mỗi trang một store. Tin chưa gửi xong được nạp lại từ lần mở trước. */
export const createCustomerStore = () =>
  configureStore({
    reducer: { customer: customerReducer },
    // Bấm một phòng ở trang giới thiệu thì vào đúng phòng đó: /chat?phong=ky-thuat
    preloadedState: { customer: { ...customerInitial, department: readDepartmentId(location.search), outbox: loadOutbox(localStorage, CUSTOMER_OUTBOX) } },
  });

export const createAgentStore = () =>
  configureStore({
    reducer: { agent: agentReducer, manager: managerReducer },
    preloadedState: { agent: { ...agentInitial, outbox: loadOutbox(sessionStorage, AGENT_OUTBOX) } },
  });
