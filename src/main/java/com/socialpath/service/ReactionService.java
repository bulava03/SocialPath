package com.socialpath.service;

import com.socialpath.dto.response.PublicationPresentable;
import com.socialpath.dto.response.ReactionPeople;
import com.socialpath.dto.response.ReactionPeople.Person;
import com.socialpath.dto.response.ReactionsView;
import com.socialpath.entity.Publication;
import com.socialpath.entity.ReactionKind;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reactions to posts and comments: one of a person to each, which they can
 * change or take back. Who reacted is kept for a limited time after the post;
 * then only the numbers stay, and the post takes no more reactions.
 */
@Service
public class ReactionService {

    private static final int PORTION = 50;
    /** The names go a little after the post is closed, when nobody can be in the middle of reacting. */
    private static final Duration MARGIN = Duration.ofHours(1);
    private static final String POST = "post";

    private final NamedParameterJdbcTemplate jdbc;
    private final CommentsService commentsService;
    private final GroupService groupService;
    private final Period kept;

    /** What is known of the reactions to one post. */
    private static final class Found {
        private final Map<ReactionKind, Long> counts = new EnumMap<>(ReactionKind.class);
        private ReactionKind mine;
        private boolean summedUp;

        private void add(ResultSet row) throws SQLException {
            ReactionKind kind = ReactionKind.valueOf(row.getString("kind"));
            counts.merge(kind, row.getLong("total"), Long::sum);
            summedUp |= row.getBoolean("summed_up");
            mine = row.getBoolean("mine") ? kind : mine;
        }
    }

    /**
     * Creates the service.
     * @param jdbc the database
     * @param commentsService finds posts and where they are
     * @param groupService tells who is a member
     * @param kept how long after a post the names are kept
     */
    public ReactionService(NamedParameterJdbcTemplate jdbc, CommentsService commentsService, GroupService groupService,
                           @Value("${app.reactions.names-kept}") Period kept) {
        this.jdbc = jdbc;
        this.commentsService = commentsService;
        this.groupService = groupService;
        this.kept = kept;
    }

    /**
     * Adds the reactions to loaded posts and comments, with one query for all of them.
     * @param posts the posts with their loaded replies
     * @param viewer whose own reactions are marked
     * @return the same posts
     */
    public List<PublicationPresentable> addTo(List<PublicationPresentable> posts, String viewer) {
        List<PublicationPresentable> all = new ArrayList<>();
        collect(posts, all);
        Map<Long, Found> found = find(all.stream().map(PublicationPresentable::getId).toList(), viewer);
        all.forEach(post -> post.setReactions(view(found.get(post.getId()), post.getCreatedAt())));
        return posts;
    }

    private static void collect(List<PublicationPresentable> posts, List<PublicationPresentable> all) {
        for (PublicationPresentable post : posts) {
            all.add(post);
            collect(post.getPublications(), all);
        }
    }

    private Map<Long, Found> find(List<Long> ids, String viewer) {
        Map<Long, Found> found = new HashMap<>();
        if (ids.isEmpty()) {
            return found;
        }
        jdbc.query("""
                SELECT publication_id, kind, COUNT(*) AS total, MAX(user_login = :viewer) AS mine, FALSE AS summed_up
                FROM publication_reactions WHERE publication_id IN (:ids) GROUP BY publication_id, kind
                UNION ALL
                SELECT publication_id, kind, total, FALSE, TRUE FROM publication_reaction_totals
                WHERE publication_id IN (:ids)
                """, Map.of("ids", ids, "viewer", viewer),
                (RowCallbackHandler) row -> found.computeIfAbsent(row.getLong("publication_id"), id -> new Found()).add(row));
        return found;
    }

    private ReactionsView view(Found found, LocalDateTime createdAt) {
        // Summed up already: the setting may have been longer since.
        boolean open = createdAt.isAfter(LocalDateTime.now().minus(kept)) && (found == null || !found.summedUp);
        return found == null ? new ReactionsView(Map.of(), null, open)
                : new ReactionsView(found.counts, open ? found.mine : null, open);
    }

    /**
     * Reacts to a post or comment, instead of any earlier reaction to it. In
     * a group only members may, as with comments; taking a reaction back is
     * open to those who have left as well.
     * @param login the signed-in user
     * @param id the post or comment
     * @param kind the reaction, or null to take it back
     * @return the reactions as they are now
     */
    @Transactional
    public ReactionsView react(String login, Long id, ReactionKind kind) {
        Publication post = require(id);
        if (!of(post, login).open()) {
            throw new IllegalArgumentException("This post is too old to react to.");
        }
        if (kind == null) {
            jdbc.update("DELETE FROM publication_reactions WHERE publication_id = :post AND user_login = :login",
                    Map.of(POST, id, "login", login));
        } else {
            if (!mayReact(login, post)) {
                throw new ForbiddenOperationException("Only group members can react here");
            }
            jdbc.update("""
                    INSERT INTO publication_reactions (publication_id, user_login, kind) VALUES (:post, :login, :kind)
                    ON DUPLICATE KEY UPDATE kind = :kind
                    """, Map.of(POST, id, "login", login, "kind", kind.name()));
        }
        return of(post, login);
    }

    /**
     * Whether a user may react where a post or comment is.
     * @param login the user
     * @param id the post or comment
     * @return false in a group they are not a member of
     */
    public boolean mayReact(String login, Long id) {
        return mayReact(login, require(id));
    }

    private boolean mayReact(String login, Publication post) {
        ThreadPlace place = commentsService.placeOf(post);
        return !place.inGroup() || groupService.getGroup(place.groupId().toString()).isMember(login);
    }

    /**
     * The people who have reacted, while that is kept.
     * @param id the post or comment
     * @param before continue below this portion; null for the latest
     * @return the people; nobody once only the numbers are left
     */
    public ReactionPeople people(Long id, Long before) {
        if (!of(require(id), "").open()) {
            return new ReactionPeople(List.of(), null);
        }
        List<Long> ids = new ArrayList<>();
        List<Person> people = jdbc.query("""
                SELECT r.id, r.kind, u.login, u.first_name, u.last_name, u.image_id
                FROM publication_reactions r JOIN users u ON u.login = r.user_login
                WHERE r.publication_id = :post AND r.id < :before ORDER BY r.id DESC LIMIT :portion
                """, Map.of(POST, id, "before", before == null ? Long.MAX_VALUE : before, "portion", PORTION + 1),
                (row, number) -> {
                    ids.add(row.getLong("id"));
                    String last = row.getString("last_name");
                    return new Person(row.getString("login"), row.getString("first_name") + (last == null ? "" : " " + last),
                            row.getString("image_id"), ReactionKind.valueOf(row.getString("kind")));
                });
        boolean more = people.size() > PORTION;
        return new ReactionPeople(more ? people.subList(0, PORTION) : people, more ? ids.get(PORTION - 1) : null);
    }

    /** Leaves only the numbers of the reactions to old posts. */
    @Transactional
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT4M")
    public void forgetNames() {
        jdbc.update("CALL forget_reactions(:before)", Map.of("before", LocalDateTime.now().minus(kept).minus(MARGIN)));
    }

    private ReactionsView of(Publication post, String viewer) {
        return view(find(List.of(post.getId()), viewer).get(post.getId()), post.getCreatedAt());
    }

    private Publication require(Long id) {
        Publication post = commentsService.findById(id);
        if (post == null) {
            throw new ResourceNotFoundException("This post has been deleted.");
        }
        return post;
    }
}
