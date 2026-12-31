package entities;

/** Một câu hỏi thường gặp mà bot tự trả lời khi khách đang chờ. */
public final class Faq {
    public String id;
    /** Các cụm từ khóa, cách nhau bằng dấu phẩy: "đổi mật khẩu, quên mật khẩu". Khách nhắn có một cụm là khớp. */
    public String keywords;
    public String answer;
}
