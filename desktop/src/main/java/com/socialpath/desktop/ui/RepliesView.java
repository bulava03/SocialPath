package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;
import com.socialpath.desktop.model.Replies;
import javafx.scene.control.Button;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;

/** The replies to a post or comment: those already loaded, and a button for the others. */
class RepliesView extends VBox {

    private final FeedContext feed;
    private final Post parent;
    private final int depth;
    private final VBox shown = new VBox();
    private final Button more = Ui.button("", "quiet", this::loadMore);
    private final FormMessage message = new FormMessage();
    private long hidden;
    private long next;
    private Long before;

    RepliesView(FeedContext feed, Post parent, int depth) {
        this.feed = feed;
        this.parent = parent;
        this.depth = depth;
        more.getStyleClass().add("replies-more");
        more.setTranslateX(-10);
        getChildren().addAll(shown, more, message);
        parent.replies().forEach(reply -> insert(shown.getChildren().size(), reply));
        waiting(parent.hiddenReplies(), parent.nextReplies(), parent.repliesBefore());
    }

    /**
     * Shows a reply just published here.
     * @param reply the reply
     */
    void add(Post reply) {
        if (shown.getChildren().isEmpty() && hidden > 0) {
            // None are open yet: open them, the new one comes first.
            loadMore();
        } else {
            insert(0, reply);
        }
    }

    private void loadMore() {
        message.clear();
        more.setDisable(true);
        more.setText("Loading…");
        feed.session().run(() -> feed.session().posts().replies(parent.id(), before), this::append, error -> {
            waiting(hidden, next, before);
            message.error(error);
        });
    }

    private void append(Replies portion) {
        List<Long> known = shown.getChildren().stream().map(node -> (Long) node.getUserData()).toList();
        portion.items().stream().filter(reply -> !known.contains(reply.id()))
                .forEach(reply -> insert(shown.getChildren().size(), reply));
        waiting(portion.remaining(), portion.nextReplies(), portion.nextBefore());
    }

    private void waiting(long newHidden, long newNext, Long newBefore) {
        hidden = newHidden;
        next = newNext;
        before = newBefore;
        more.setDisable(false);
        more.setText(RepliesText.of(!shown.getChildren().isEmpty(), hidden, next));
        Ui.show(more, hidden > 0);
    }

    private void insert(int index, Post reply) {
        Region divider = new Region();
        divider.getStyleClass().add("divider");
        VBox block = new VBox(12);
        block.setStyle("-fx-padding: 12 0 0 0;");
        block.setUserData(reply.id());
        block.getChildren().addAll(divider,
                new PostView(feed, reply, depth + 1, () -> shown.getChildren().remove(block)));
        shown.getChildren().add(index, block);
    }

    void checkVideos() {
        views().forEach(PostView::checkVideos);
    }

    boolean isPlaying() {
        return views().stream().anyMatch(PostView::isPlaying);
    }

    private List<PostView> views() {
        return shown.getChildren().stream().map(node -> (PostView) ((VBox) node).getChildren().get(1))
                .filter(Objects::nonNull).toList();
    }
}
