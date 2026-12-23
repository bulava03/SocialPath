package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Decision;
import com.socialpath.desktop.model.SentReport;

import java.util.List;
import java.util.Map;

/** The reports the user has sent, and the administrators' decisions about them. */
public class ModerationApi {

    private final ApiClient client;

    /**
     * What there is to look at.
     * @param reports whether the user has sent any reports
     * @param decisions whether there are any decisions about them
     */
    public record Overview(boolean reports, boolean decisions) {
    }

    /**
     * Creates the requests.
     * @param client a client of a signed-in user, or for the decisions one with a pass
     */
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
        return client.getList("/api/decisions", Decision.class);
    }

    public void appeal(long decision, String text) {
        client.post("/api/decisions/" + decision + "/appeal", Map.of("text", text));
    }
}
