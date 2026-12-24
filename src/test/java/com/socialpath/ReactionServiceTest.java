package com.socialpath;

import com.socialpath.dto.response.PublicationPresentable;
import com.socialpath.dto.response.ReactionPeople;
import com.socialpath.dto.response.ReactionsView;
import com.socialpath.entity.Group;
import com.socialpath.entity.Publication;
import com.socialpath.entity.ReactionKind;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.service.CommentsService;
import com.socialpath.service.GroupService;
import com.socialpath.service.ReactionService;
import com.socialpath.service.ThreadPlace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Reactions against the real database: one of a person, and only numbers once a post is old. */
class ReactionServiceTest extends MySqlRepositoryTest {

    private final CommentsService comments = mock(CommentsService.class);
    private final GroupService groups = mock(GroupService.class);
    private ReactionService reactions;

    @BeforeEach
    void people() {
        List.of("alex", "bob", "carol").forEach(this::user);
        reactions = new ReactionService(new NamedParameterJdbcTemplate(jdbc), comments, groups, Period.ofYears(1));
        when(comments.placeOf(any())).thenReturn(new ThreadPlace(null, "alex"));
    }

    private long post(LocalDateTime createdAt) {
        jdbc.update("INSERT INTO publications (author_login, text, created_at) VALUES ('alex', 'Text', ?)", createdAt);
        long id = jdbc.queryForObject("SELECT MAX(id) FROM publications", Long.class);
        Publication post = new Publication();
        post.setId(id);
        post.setCreatedAt(createdAt);
        when(comments.findById(id)).thenReturn(post);
        return id;
    }

    private void old(long id) {
        LocalDateTime before = LocalDateTime.now().minusYears(1).minusDays(1);
        jdbc.update("UPDATE publications SET created_at = ? WHERE id = ?", before, id);
        comments.findById(id).setCreatedAt(before);
    }

    private static PublicationPresentable shown(long id, List<PublicationPresentable> replies) {
        return new PublicationPresentable(id, "alex", "Alex", null, "Text", LocalDateTime.now(), List.of(), false, null,
                replies, 0, 0, null);
    }

    @Test
    void aPerson_HasOneReaction_WhichCanBeChangedAndTakenBack() {
        long post = post(LocalDateTime.now());
        reactions.react("bob", post, ReactionKind.LIKE);
        reactions.react("carol", post, ReactionKind.WOW);
        ReactionsView now = reactions.react("bob", post, ReactionKind.WOW);
        assertEquals(Map.of(ReactionKind.WOW, 2L), now.counts());
        assertEquals(ReactionKind.WOW, now.mine());
        assertEquals("Wow: 2", now.getSummary());

        now = reactions.react("bob", post, null);
        assertEquals(1, now.getTotal());
        assertNull(now.mine());
    }

    @Test
    void aFeed_GetsTheReactionsToPostsAndReplies() {
        long post = post(LocalDateTime.now());
        long other = post(LocalDateTime.now());
        reactions.react("bob", post, ReactionKind.LIKE);
        reactions.react("carol", post, ReactionKind.LIKE);
        reactions.react("carol", other, ReactionKind.SAD);
        PublicationPresentable reply = shown(other, List.of());
        PublicationPresentable shown = reactions.addTo(List.of(shown(post, List.of(reply))), "carol").getFirst();
        assertEquals(new ReactionsView(Map.of(ReactionKind.LIKE, 2L), ReactionKind.LIKE, true), shown.getReactions());
        assertEquals(ReactionKind.SAD, reply.getReactions().mine());
        assertTrue(reactions.addTo(List.of(), "carol").isEmpty());
    }

    @Test
    void thePeople_ComeInPortions_TheLatestFirst() {
        long post = post(LocalDateTime.now());
        IntStream.range(0, 51).forEach(i -> {
            user("user" + i);
            reactions.react("user" + i, post, ReactionKind.LOVE);
        });
        ReactionPeople first = reactions.people(post, null);
        assertEquals(50, first.people().size());
        assertEquals("user50", first.people().getFirst().login());
        ReactionPeople last = reactions.people(post, first.nextBefore());
        assertEquals(List.of("user0"), last.people().stream().map(ReactionPeople.Person::login).toList());
        assertNull(last.nextBefore());
    }

    @Test
    void onceAPostIsOld_OnlyTheNumbersStay() {
        long recent = post(LocalDateTime.now());
        long post = post(LocalDateTime.now());
        reactions.react("bob", post, ReactionKind.LIKE);
        reactions.react("carol", post, ReactionKind.LIKE);
        reactions.react("carol", recent, ReactionKind.LIKE);
        old(post);
        // Closed at once, whenever the names are deleted.
        assertTrue(reactions.people(post, null).people().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> reactions.react("alex", post, ReactionKind.LIKE));

        reactions.forgetNames();
        reactions.forgetNames();
        assertEquals(List.of(recent), jdbc.queryForList("SELECT publication_id FROM publication_reactions", Long.class));
        ReactionsView left = reactions.addTo(List.of(shown(post, List.of())), "bob").getFirst().getReactions();
        assertEquals(Map.of(ReactionKind.LIKE, 2L), left.counts());
        assertFalse(left.open(), "it stays closed even if the names are kept for longer from now on");
        assertNull(left.mine());
    }

    @Test
    void inAGroup_OnlyMembersReact_ButAnyoneTakesTheirReactionBack() {
        long post = post(LocalDateTime.now());
        Group group = mock(Group.class);
        when(comments.placeOf(any())).thenReturn(new ThreadPlace(5L, null));
        when(groups.getGroup("5")).thenReturn(group);
        when(group.isMember("bob")).thenReturn(true);
        assertThrows(ForbiddenOperationException.class, () -> reactions.react("carol", post, ReactionKind.LIKE));
        reactions.react("bob", post, ReactionKind.LIKE);
        when(group.isMember("bob")).thenReturn(false);
        assertFalse(reactions.mayReact("bob", post));
        assertEquals(0, reactions.react("bob", post, null).getTotal());
        assertThrows(ResourceNotFoundException.class, () -> reactions.react("bob", 404L, ReactionKind.LIKE));
    }

    @Test
    void theReactions_GoWithTheirPost() {
        long post = post(LocalDateTime.now());
        reactions.react("bob", post, ReactionKind.LIKE);
        jdbc.update("DELETE FROM publications WHERE id = ?", post);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM publication_reactions", Integer.class));
    }
}
