package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Block;
import com.socialpath.desktop.model.Decision;
import com.socialpath.desktop.model.Notification;
import com.socialpath.desktop.model.SentReport;

import java.util.List;
import java.util.Map;

/**
 * The reports the user has sent, the administrators' decisions about them,
 * and the notifications: all that is left while the account is blocked.
 */
public class ModerationApi {

    private final ApiClient client;

    /**
     * What there is to look at.
     * @param block the block of the account, or null
     * @param reports whether the user has sent any reports
     * @param decisions whether there are any decisions about them
     * @param unread how many notifications they have not read
     */
    public record Overview(Block block, boolean reports, boolean decisions, int unread) {
    }

    public ModerationApi(ApiClient client) {
        this.client = client;
    }

    public Overview overview() {
        return client.get("/api/me/moderation", Overview.class);
    }

    public List<SentReport> reports() {
        return client.getList("/api/me/reports", SentReport.class);
    }

    public List<Decision> decisions() {
        return client.getList("/api/me/decisions", Decision.class);
    }

    public void appeal(long decision, String text) {
        client.post("/api/me/decisions/" + decision + "/appeal", Map.of("text", text));
    }

    /**
     * The latest notifications; they count as read from now on.
     * @return the notifications, newest first
     */
    public List<Notification> notifications() {
        List<Notification> latest = client.getList("/api/me/notifications", Notification.class);
        if (!latest.isEmpty()) {
            client.post("/api/me/notifications/read", Map.of("latest", latest.getFirst().id()));
        }
        return latest;
    }
}
