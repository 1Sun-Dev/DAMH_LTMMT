package entities;

/** Người đang dùng một kết nối. Giống req.user bên Express. */
public final class User {
    public final Role role;
    /** Tên đăng nhập. */
    public final String id;

    public User(Role role, String id) {
        this.role = role;
        this.id = id;
    }
}
