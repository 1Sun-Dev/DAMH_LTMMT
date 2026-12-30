package entities;

/** Một phòng ban. Mọi phòng có quyền như nhau, chỉ khác hàng đợi. */
public final class Department {
    public String id;
    public String name;
    /** Đã ẩn: khách mới không vào được, cuộc chat cũ vẫn còn. */
    public boolean hidden;
}
