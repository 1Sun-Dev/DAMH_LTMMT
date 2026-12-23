package chat.security;

/** Các con số bảo mật, gom một chỗ để dễ chỉnh. */
public final class SecurityConfig {
    /** Token khách sống bao lâu kể từ lần hoạt động cuối. */
    public long customerTokenTtlMs = 24 * 60 * 60 * 1000L;

    /** Sai bao nhiêu lần (cùng tài khoản + cùng IP) thì phải chờ, và chờ bao lâu. */
    public int maxLoginFails = 5;
    public long loginBlockMs = 5 * 60 * 1000L;

    /** Tốc độ gửi tin đều đặn, và số tin được gửi dồn một lúc (vd. gửi bù sau khi rớt mạng). */
    public double messagesPerSecond = 5;
    public int messageBurst = 20;
    /** Bị từ chối quá số này mà vẫn gửi dồn thì ngắt kết nối. */
    public int maxRejected = 50;
}
