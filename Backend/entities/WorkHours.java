package entities;

/** Giờ làm việc, dùng chung cho mọi phòng ban. */
public final class WorkHours {
    /** false = lúc nào cũng coi là trong giờ. */
    public boolean enabled;
    /** Các thứ làm việc, cách nhau bằng dấu phẩy. 1 = thứ Hai, 7 = Chủ nhật. */
    public String days = "1,2,3,4,5";
    /** Dạng "08:00". Luôn đủ 2 chữ số nên so sánh như so chữ là đúng thứ tự. */
    public String open = "08:00";
    public String close = "17:30";
}
