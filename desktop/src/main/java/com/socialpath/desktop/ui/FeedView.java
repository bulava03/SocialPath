package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;
import com.socialpath.desktop.ui.FeedModel.State;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.List;
import java.util.stream.Stream;

/** The posts of a page: more are loaded while scrolling, new ones are noticed. */
class FeedView extends VBox {

    private static final Duration NEWS_EVERY = Duration.seconds(30);
    private static final Duration VIDEOS_EVERY = Duration.seconds(5);
    /** How far from the end, in pixels, the next portion starts loading. */
    private static final double AHEAD = 900;

    private final FeedContext feed;
    private final FeedModel model;
    private final ScrollPane scroll;
    private final VBox posts = new VBox(16);
    private final VBox end = new VBox(12);

    FeedView(FeedContext feed, FeedModel model, Page page) {
        this.feed = feed;
        this.model = model;
        this.scroll = page.scroll();
        setSpacing(16);
        end.setAlignment(Pos.CENTER);
        getChildren().addAll(posts, end);

        model.posts().addListener(this::showChange);
        model.stateProperty().addListener((property, before, now) -> showEnd());
        model.newsProperty().addListener((property, before, now) -> newsFound());
        addNewsButton(page);
        scroll.vvalueProperty().addListener((property, before, now) -> {
            if (model.newsProperty().get()) {
                newsFound();
            }
        });
        // How far the end is can be told only once everything is in its place:
        // the page may move later than its scroll bar, and with no other event.
        Runnable whenLaidOut = this::loadAhead;
        sceneProperty().addListener((property, before, now) -> {
            if (before != null) {
                before.removePostLayoutPulseListener(whenLaidOut);
            }
            if (now != null) {
                now.addPostLayoutPulseListener(whenLaidOut);
            }
        });

        repeat(page, NEWS_EVERY, model::checkNews);
        repeat(page, VIDEOS_EVERY, () -> views().forEach(PostView::checkVideos));
        showEnd();
        model.refresh();
    }

    private void repeat(Page page, Duration every, Runnable action) {
        Timeline timer = new Timeline(new KeyFrame(every, event -> {
            if (getScene() != null && getScene().getWindow() instanceof Stage stage && !stage.isIconified()) {
                action.run();
            }
        }));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
        page.onClose(timer::stop);
    }

    private void addNewsButton(Page page) {
        Button news = Ui.button("New posts · Refresh", "primary", () -> {
            model.refresh();
            scrollToFeed();
        });
        news.getStyleClass().add("feed-news");
        news.setPadding(new Insets(0, 22, 0, 22));
        Ui.showWhen(news, model.newsProperty());
        StackPane.setAlignment(news, Pos.TOP_CENTER);
        StackPane.setMargin(news, new Insets(12, 0, 0, 0));
        page.getChildren().add(news);
    }

    /** At the top, with nothing begun, the feed refreshes by itself; otherwise the button waits. */
    private void newsFound() {
        if (model.newsProperty().get() && model.stateProperty().get() != State.LOADING && positionInWindow() >= 0
                && !feed.hasDrafts() && views().stream().noneMatch(PostView::isPlaying)) {
            model.refresh();
        }
    }

    private void showChange(ListChangeListener.Change<? extends Post> change) {
        while (change.next()) {
            posts.getChildren().remove(change.getFrom(), change.getFrom() + change.getRemovedSize());
            List<Node> added = change.getAddedSubList().stream().map(this::view).toList();
            posts.getChildren().addAll(change.getFrom(), added);
        }
        showEnd();
    }

    private Node view(Post post) {
        return new PostView(feed, post, 0, () -> model.deleted(post));
    }

    private List<PostView> views() {
        return posts.getChildren().stream().flatMap(node -> node instanceof PostView view ? Stream.of(view)
                : Stream.empty()).toList();
    }

    private void showEnd() {
        end.getChildren().clear();
        end.getStyleClass().remove("empty-note");
        State state = model.stateProperty().get();
        if (state == State.LOADING) {
            note(Ui.spinner());
        } else if (state == State.FAILED) {
            note(Ui.label("Could not load more posts."), Ui.button("Retry", "soft", model::loadMore));
        } else if (state == State.END && model.posts().isEmpty()) {
            note(Ui.label("No posts yet.", "muted"));
        }
    }

    private void note(Node... lines) {
        end.getStyleClass().add("empty-note");
        end.getChildren().setAll(lines);
    }

    private double positionInWindow() {
        return scroll.sceneToLocal(localToScene(0, 0)).getY();
    }

    private void loadAhead() {
        if (getScene() == null || model.stateProperty().get() != State.MORE) {
            return;
        }
        double bottom = positionInWindow() + getHeight();
        if (bottom < scroll.getViewportBounds().getHeight() + AHEAD) {
            model.loadMore();
        }
    }

    private void scrollToFeed() {
        double beyond = scroll.getContent().getBoundsInLocal().getHeight() - scroll.getViewportBounds().getHeight();
        double offset = positionInWindow() + scroll.getVvalue() * Math.max(beyond, 0);
        scroll.setVvalue(beyond <= 0 ? 0 : Math.min(1, offset / beyond));
    }
}
