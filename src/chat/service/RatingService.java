package chat.service;

import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import java.util.Map;

/** Khách chấm sao sau khi phiên kết thúc. */
public final class RatingService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Store store;

    public RatingService(ChatState state, AccessControl access, Notifier notifier, Store store) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.store = store;
    }

    public void rate(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            Identity cl = access.client(c);
            if (cl == null) return;
            if (cl.agent) { notifier.error(c, "Chỉ khách hàng được đánh giá"); return; }
            Session s = state.sessions.get(cl.id);
            long stars = Json.num(m, "stars", 0);
            if (s.status != SessionStatus.ENDED) { notifier.error(c, "Chỉ đánh giá sau khi phiên kết thúc"); return; }
            if (s.rating != 0) { notifier.error(c, "Bạn đã đánh giá phiên này"); return; }
            if (stars < 1 || stars > 5) { notifier.error(c, "Số sao phải từ 1 đến 5"); return; }
            String comment = Json.str(m, "comment");
            s.rating = (int) stars;
            s.ratingComment = comment == null ? "" : comment.trim().substring(0, Math.min(300, comment.trim().length()));
            Log.info("ĐÁNH GIÁ phiên " + s.id + ": " + stars + " sao");
            store.ratings.append(Json.stringify(Json.obj("sessionId", s.id, "agent", s.agent, "customer", s.customerName,
                    "stars", s.rating, "comment", s.ratingComment, "ts", System.currentTimeMillis())));
            store.sessions.save(s);
            c.send(Json.stringify(Json.obj("type", "rated", "stars", s.rating)));
        }
    }
}
