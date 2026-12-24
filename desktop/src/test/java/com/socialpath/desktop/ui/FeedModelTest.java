package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;
import com.socialpath.desktop.model.PostPage;
import com.socialpath.desktop.model.Reactions;
import com.socialpath.desktop.ui.FeedModel.State;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Requests wait in a queue until the test answers them. */
class FeedModelTest {

    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private boolean serverIsDown;
    private long newest = 9;
    private FeedModel model;

    @BeforeEach
    void open() {
        model = new FeedModel(new FeedModel.Source() {
            @Override
            public PostPage posts(Long before) {
                long from = before == null ? newest : before - 1;
                long to = Math.max(1, from - 3);
                List<Post> posts = LongStream.iterate(from, id -> id >= to, id -> id - 1).mapToObj(FeedModelTest::post)
                        .toList();
                return new PostPage(posts, to == 1 ? null : to);
            }

            @Override
            public long latest() {
                return newest;
            }
        }, new FeedModel.Requests() {
            @Override
            public <T> void run(Callable<T> request, Consumer<T> onSuccess, Consumer<String> onError) {
                waiting.add(() -> {
                    try {
                        if (serverIsDown) {
                            throw new IllegalStateException("down");
                        }
                        onSuccess.accept(request.call());
                    } catch (Exception e) {
                        onError.accept(e.getMessage());
                    }
                });
            }
        });
        model.refresh();
    }

    private static Post post(long id) {
        return new Post(id, new Post.Author("anna", "Anna", null), "Text", Instant.EPOCH, List.of(), null, List.of(),
                0, 0, null, new Reactions(Map.of(), null, true));
    }

    private void answer() {
        waiting.remove().run();
    }

    private List<Long> shown() {
        return model.posts().stream().map(Post::id).toList();
    }

    @Test
    void portions_FollowEachOtherToTheEnd() {
        answer();
        assertEquals(List.of(9L, 8L, 7L, 6L), shown());

        model.loadMore();
        model.loadMore();
        assertEquals(1, waiting.size(), "a portion on its way is not asked for again");
        answer();
        model.loadMore();
        answer();

        assertEquals(List.of(9L, 8L, 7L, 6L, 5L, 4L, 3L, 2L, 1L), shown());
        assertEquals(State.END, model.stateProperty().get());
        model.loadMore();
        assertTrue(waiting.isEmpty());
    }

    @Test
    void failedPortion_CanBeRetried() {
        serverIsDown = true;
        answer();
        assertEquals(State.FAILED, model.stateProperty().get());

        serverIsDown = false;
        model.loadMore();
        answer();
        serverIsDown = true;
        model.loadMore();
        answer();
        assertEquals(State.FAILED, model.stateProperty().get());
        assertEquals(4, shown().size());

        serverIsDown = false;
        model.loadMore();
        answer();
        assertEquals(8, shown().size());
    }

    @Test
    void news_ComeOnlyWithNewerPosts_AndGoWithARefresh() {
        answer();
        model.checkNews();
        answer();
        assertFalse(model.newsProperty().get());

        newest = 10;
        model.checkNews();
        answer();
        assertTrue(model.newsProperty().get());
        assertEquals(9L, shown().getFirst(), "the feed does not change by itself");

        model.refresh();
        answer();
        assertFalse(model.newsProperty().get());
        assertEquals(10L, shown().getFirst());
    }

    @Test
    void portionAskedBeforeARefresh_IsIgnored() {
        answer();
        model.loadMore();
        newest = 20;
        model.refresh();
        answer();
        answer();

        assertEquals(List.of(20L, 19L, 18L, 17L), shown());
        assertEquals(State.MORE, model.stateProperty().get());
    }

    @Test
    void publishedAndDeletedPosts() {
        answer();
        model.published(post(50));
        model.deleted(post(8));

        assertEquals(List.of(50L, 9L, 7L, 6L), shown());
    }
}
