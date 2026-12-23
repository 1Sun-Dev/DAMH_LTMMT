package chat;

import chat.handler.MessageRouter;
import chat.model.ChatState;
import chat.net.WebServer;
import chat.security.AccessControl;
import chat.security.CustomerTokens;
import chat.security.LoginGuard;
import chat.security.RateLimiter;
import chat.security.SecurityConfig;
import chat.service.AgentConnector;
import chat.service.AgentTimeoutChecker;
import chat.service.Assignment;
import chat.service.DisconnectService;
import chat.service.EndSessionService;
import chat.service.JoinService;
import chat.service.LeaveService;
import chat.service.LoginService;
import chat.service.MessageService;
import chat.service.Notifier;
import chat.service.RatingService;
import chat.service.ResumeService;
import chat.service.StateLoader;
import chat.service.TransferService;
import chat.service.TypingService;
import chat.service.Views;
import chat.store.Store;
import java.io.IOException;
import java.nio.file.Path;

/** Nơi duy nhất nối các phần lại với nhau: store -> state -> service -> router -> server mạng. */
public final class ChatApp {
    public final WebServer web;
    private final AgentTimeoutChecker timeouts;
    private final Store store;

    public ChatApp(int port, Path dataDir, Path webDir, long agentGraceMs) throws IOException {
        this(port, dataDir, webDir, agentGraceMs, new SecurityConfig());
    }

    public ChatApp(int port, Path dataDir, Path webDir, long agentGraceMs, SecurityConfig config) throws IOException {
        store = new Store(dataDir);
        ChatState state = StateLoader.load(store);

        // Bảo mật
        AccessControl access = new AccessControl(state);
        CustomerTokens tokens = new CustomerTokens(state, config);
        LoginGuard loginGuard = new LoginGuard(config);
        RateLimiter limiter = new RateLimiter(config);

        // Phần dùng chung
        Views views = new Views(state);
        Notifier notifier = new Notifier(state, views);
        Assignment assignment = new Assignment(state, notifier, views, store);
        AgentConnector connector = new AgentConnector(state, notifier, views, assignment);

        // Mỗi service một chức năng
        JoinService join = new JoinService(state, access, notifier, views, assignment, store, tokens);
        LoginService login = new LoginService(state, access, notifier, assignment, connector, loginGuard);
        ResumeService resume = new ResumeService(state, access, notifier, views, connector, tokens, store);
        MessageService message = new MessageService(state, access, notifier, store, tokens);
        TypingService typing = new TypingService(state, access, notifier);
        TransferService transfer = new TransferService(state, access, notifier, views, assignment, store);
        EndSessionService end = new EndSessionService(state, access, notifier, views, assignment, store);
        LeaveService leave = new LeaveService(state, access, notifier, tokens, end, store);
        RatingService rating = new RatingService(state, access, notifier, store);
        DisconnectService disconnect = new DisconnectService(state, notifier, tokens, agentGraceMs);
        timeouts = new AgentTimeoutChecker(state, notifier, assignment, agentGraceMs);

        // Bảng định tuyến: type của tin -> service xử lý
        MessageRouter router = new MessageRouter(access, disconnect, limiter)
                .on("customer_join", join::join)
                .on("agent_login", login::login)
                .on("logout", (c, m) -> login.logout(c))
                .on("resume", resume::resume)
                .on("msg", message::send)
                .on("typing", typing::typing)
                .on("transfer", transfer::transfer)
                .on("end_session", end::end)
                .on("leave", leave::leave)
                .on("rate", rating::rate);

        web = new WebServer(port, webDir, router);
    }

    public void start() throws IOException {
        timeouts.start();
        web.start();
    }

    public void stop() {
        web.stop();
        timeouts.stop();
        store.flush();
    }
}
