package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Friendship;
import com.socialpath.desktop.model.GroupSummary;
import com.socialpath.desktop.model.Person;
import com.socialpath.desktop.model.Profile;
import com.socialpath.desktop.model.SearchResults;

import java.util.List;
import java.util.Map;

/** Users' pages, friendships and the search. */
public class PeopleApi {

    private final ApiClient client;

    private record Relation(Friendship status) {
    }

    public PeopleApi(ApiClient client) {
        this.client = client;
    }

    public Profile profile(String login) {
        return client.get(user(login), Profile.class);
    }

    public List<Person> friends(String login) {
        return client.getList(user(login) + "/friends", Person.class);
    }

    public List<GroupSummary> groups(String login) {
        return client.getList(user(login) + "/groups", GroupSummary.class);
    }

    public List<Person> friendRequests() {
        return client.getList("/api/me/friend-requests", Person.class);
    }

    /**
     * Sends a friend request, or accepts the other user's.
     * @param login the other user
     * @return the relation now
     */
    public Friendship befriend(String login) {
        return client.put(user(login) + "/friendship", Relation.class).status();
    }

    /**
     * Unfriends, cancels one's own request or declines the other user's.
     * @param login the other user
     * @return the relation now
     */
    public Friendship unfriend(String login) {
        return client.delete(user(login) + "/friendship", Relation.class).status();
    }

    /**
     * Reports a user to the site's administrators.
     * @param login the user
     * @param reason the reason's code
     * @param comment more about it, may be empty
     */
    public void report(String login, String reason, String comment) {
        client.post(user(login) + "/reports", Map.of("reason", reason, "comment", comment));
    }

    public SearchResults search(String text) {
        return client.get("/api/search?text=" + ApiClient.encode(text), SearchResults.class);
    }

    private static String user(String login) {
        return "/api/users/" + ApiClient.encode(login);
    }
}
