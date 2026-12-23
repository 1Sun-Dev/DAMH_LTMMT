package chat.model;

import chat.net.WebSocketConnection;
import java.util.LinkedHashSet;
import java.util.Set;

/** Một nhân viên hỗ trợ và các phiên đang phụ trách. */
public final class Agent {
    public final String username, name, passwordHash;
    public String token;
    public WebSocketConnection conn;
    public boolean online;
    public long disconnectedAt;
    public final Set<String> sessions = new LinkedHashSet<>();

    public Agent(String username, String name, String passwordHash) {
        this.username = username;
        this.name = name;
        this.passwordHash = passwordHash;
    }
}
