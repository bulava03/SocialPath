package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Post;
import com.socialpath.desktop.model.PostPage;
import com.socialpath.desktop.model.ReactionKind;
import com.socialpath.desktop.model.Reactions;
import com.socialpath.desktop.model.Replies;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Feeds, posts, comments and their files. */
public class PostsApi {

    private final ApiClient client;

    private record Latest(long latest) {
    }

    public PostsApi(ApiClient client) {
        this.client = client;
    }

    public PostPage ofUser(String login, Long before) {
        return client.get("/api/users/" + ApiClient.encode(login) + "/posts" + before(before), PostPage.class);
    }

    public PostPage ofGroup(long groupId, Long before) {
        return client.get("/api/groups/" + groupId + "/posts" + before(before), PostPage.class);
    }

    public long latestOfUser(String login) {
        return client.get("/api/users/" + ApiClient.encode(login) + "/posts/latest", Latest.class).latest();
    }

    public long latestOfGroup(long groupId) {
        return client.get("/api/groups/" + groupId + "/posts/latest", Latest.class).latest();
    }

    public Post post(long id) {
        return client.get("/api/posts/" + id, Post.class);
    }

    public Replies replies(long id, Long before) {
        return client.get("/api/posts/" + id + "/replies" + before(before), Replies.class);
    }

    /**
     * Publishes a post.
     * @param groupId the group, or null for one's own page
     * @param text the text
     * @param media the photos or the video
     * @return the new post
     */
    public Post publish(Long groupId, String text, List<Path> media) {
        return client.upload("/api/posts", form(text, media)
                .text("groupId", groupId == null ? null : groupId.toString()), Post.class);
    }

    public Post reply(long id, String text, List<Path> media) {
        return client.upload("/api/posts/" + id + "/replies", form(text, media), Post.class);
    }

    public void delete(long id) {
        client.delete("/api/posts/" + id);
    }

    /**
     * Reports a post or comment to the site's administrators.
     * @param id the post or comment
     * @param reason the reason's code
     * @param comment more about it, may be empty
     */
    public void report(long id, String reason, String comment) {
        client.post("/api/posts/" + id + "/reports", Map.of("reason", reason, "comment", comment));
    }

    /**
     * Reacts to a post or comment.
     * @param id the post or comment
     * @param kind the reaction, instead of any earlier one, or null to take it back
     * @return the reactions as they are now
     */
    public Reactions react(long id, ReactionKind kind) {
        String path = "/api/posts/" + id + "/reaction";
        return kind == null ? client.delete(path, Reactions.class)
                : client.put(path, Map.of("kind", kind.name()), Reactions.class);
    }

    public Reactions.People reactions(long id, Long before) {
        return client.get("/api/posts/" + id + "/reactions" + before(before), Reactions.People.class);
    }

    public byte[] image(String id, boolean thumbnail) {
        return client.download("/images/" + ApiClient.encode(id) + (thumbnail ? "?size=thumb" : ""));
    }

    public void saveVideo(String id, Path target) {
        client.download("/images/" + ApiClient.encode(id), target);
    }

    private static MultipartBody form(String text, List<Path> media) {
        MultipartBody form = new MultipartBody().text("text", text);
        media.forEach(file -> form.file("media", file));
        return form;
    }

    private static String before(Long id) {
        return id == null ? "" : "?before=" + id;
    }
}
