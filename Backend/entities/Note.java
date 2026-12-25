package entities;

/** Lời nhắn khách để lại khi không chờ được nhân viên. */
public final class Note {
    public String id;
    public String sessionId;
    public String department;
    public String name;
    public String contact;
    public String issue;
    public String text;
    public long ts;
    /** Username người đã xử lý. null = chưa ai xử lý. */
    public String doneBy;
}
