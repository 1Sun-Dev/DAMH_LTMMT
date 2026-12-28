package entities;

/** Một ảnh hoặc video đã gửi trong chat. Nội dung file nằm ở data/uploads/<id>. */
public final class MediaFile {
    /** Mã ngẫu nhiên 32 ký tự, cũng là tên file trên đĩa. Không đoán được nên không dò ra file của người khác. */
    public String id;
    /** File thuộc phiên chat nào: ai xem được file là do phiên này quyết định. null = ảnh đại diện. */
    public String sessionId;
    /** Ảnh đại diện của ai (tên đăng nhập). null = file gửi trong chat. */
    public String owner;
    /** "image" hoặc "video". */
    public String kind;
    /** Loại thật đọc từ nội dung file, ví dụ image/png. Không tin loại trình duyệt khai báo. */
    public String mime;
    public long size;
    /** Tên đăng nhập của người gửi. */
    public String uploader;
    public long createdAt;
}
