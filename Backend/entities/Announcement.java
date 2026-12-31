package entities;

import java.util.ArrayList;
import java.util.List;

/** Một thông báo quản lý gửi cho nhân viên. */
public final class Announcement {
    public String id;
    /** Tên đăng nhập và họ tên quản lý gửi, chép lại lúc gửi để đổi tên sau vẫn biết ai gửi. */
    public String from;
    public String fromName;
    /** Gửi cho ai, viết bằng chữ để hiện lại: "Tất cả nhân viên", "Phòng Kỹ thuật", "Nguyễn Văn An". */
    public String targetLabel;
    public String text;
    public long ts;
    /**
     * Danh sách người nhận chốt ngay lúc gửi: nhân viên vào làm sau không tự nhiên thấy thông báo cũ,
     * và quản lý đếm được "đã đọc 2/5" trên đúng 5 người lúc đó.
     */
    public final List<String> recipients = new ArrayList<>();
    public final List<String> readBy = new ArrayList<>();
}
