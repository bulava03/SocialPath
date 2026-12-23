package com.socialpath.admin.review;

import com.socialpath.admin.review.Post.Media;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** The site's posts and users. */
@Repository
public class SiteData {

    private static final Set<String> VIDEOS = Set.of("mp4", "webm");
    /** A comment has no group of its own: it is where the post of its thread is. */
    private static final String POSTS = """
            SELECT p.id, p.author_login, p.text, p.created_at, g.name AS group_name, root.author_login AS page_of,
                p.parent_id
            FROM publications p
            JOIN publications root ON root.id = COALESCE(p.root_id, p.id)
            LEFT JOIN social_groups g ON g.id = root.group_id
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    public SiteData(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public Optional<Post> post(long id) {
        return jdbc.sql(POSTS + "WHERE p.id = ?").param(id).query((row, number) -> read(row)).optional();
    }

    /**
     * The latest posts and comments of a user, wherever they are.
     * @param author the login
     * @param limit how many at most
     * @return the posts, newest first
     */
    public List<Post> latestPosts(String author, int limit) {
        return jdbc.sql(POSTS + "WHERE p.author_login = ? ORDER BY p.id DESC LIMIT ?").params(author, limit)
                .query((row, number) -> read(row)).list();
    }

    private Post read(ResultSet row) throws SQLException {
        String place = row.getString("group_name") != null ? "in the group " + row.getString("group_name")
                : "on the page of " + row.getString("page_of");
        return new Post(row.getLong("id"), row.getString("author_login"),
                row.getObject("parent_id", Long.class), row.getString("text"),
                row.getObject("created_at", LocalDateTime.class),
                (row.getObject("parent_id") != null ? "Comment " : "Post ") + place, media(row.getLong("id")));
    }

    private List<Media> media(long postId) {
        return media("publication_media m", "m.publication_id = ?", postId);
    }

    /**
     * The files of a post deleted with a decision, while they are kept.
     * @param decision the decision
     * @return the files of the post itself, not of its replies
     */
    List<Media> deletedMedia(long decision) {
        return media("deleted_publication_media m", "m.publication_id = ("
                + "SELECT MIN(id) FROM deleted_publications WHERE decision_id = ?)", decision);
    }

    private List<Media> media(String table, String condition, long id) {
        return jdbc.sql("SELECT m.file_id, COALESCE(j.status = 'READY', TRUE) AS ready FROM " + table
                + " LEFT JOIN video_jobs j ON j.file_id = m.file_id WHERE " + condition + " ORDER BY m.media_order")
                .param(id).query((row, number) -> {
                    String file = row.getString("file_id");
                    return new Media(file, VIDEOS.contains(file.substring(file.lastIndexOf('.') + 1)),
                            row.getBoolean("ready"));
                }).list();
    }

    public Optional<Person> person(String login) {
        LocalDateTime now = LocalDateTime.now(clock);
        // A registration still waiting for its phone code is not an account yet.
        return jdbc.sql("""
                SELECT login, CONCAT_WS(' ', first_name, last_name) AS name, image_id, IF(ban > ?, ban, NULL) AS blocked
                FROM users WHERE login = ? AND pending_since IS NULL
                """).params(now, login).query((row, number) -> new Person(row.getString("login"), row.getString("name"),
                        row.getString("image_id"), row.getObject("blocked", LocalDateTime.class))).optional();
    }
}
