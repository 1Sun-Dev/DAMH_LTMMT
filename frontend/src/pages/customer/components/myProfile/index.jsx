import { useSelector } from 'react-redux';

import ProfileButton from '~/components/common/profileButton';
import { selectCustomer } from '~/store/slices/customerSlice';

/** Ảnh đại diện của khách ở góc trên, bấm vào để xem và sửa thông tin. */
export default function MyProfile() {
  const { account, profileMessage } = useSelector(selectCustomer);
  return (
    <ProfileButton
      profile={account}
      message={profileMessage}
      roleLabel="Khách hàng"
      contactHint="Nhân viên đang hỗ trợ bạn sẽ thấy số điện thoại và email này để liên hệ lại khi cần."
      className="rounded-pill"
    />
  );
}
