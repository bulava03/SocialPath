package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;
import com.socialpath.desktop.model.PostPage;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** The posts of a feed: loaded in portions, refreshed when others publish. */
class FeedModel {

    /** Where the posts come from. */
    interface Source {

        PostPage posts(Long before);

        long latest();
    }

    /** Makes requests in the background. */
    @FunctionalInterface
    interface Requests {

        <T> void run(Callable<T> request, Consumer<T> onSuccess, Consumer<String> onError);
    }

    /** What the end of the feed shows. */
    enum State {
        /** A portion is on its way. */
        LOADING,
        /** There is more to load. */
        MORE,
        /** The last portion did not arrive. */
        FAILED,
        /** Everything is loaded. */
        END
    }

    private record First(long latest, PostPage page) {
    }

    private final Source source;
    private final Requests requests;
    private final ObservableList<Post> posts = FXCollections.observableArrayList();
    private final ReadOnlyObjectWrapper<State> state = new ReadOnlyObjectWrapper<>(State.LOADING);
    private final ReadOnlyBooleanWrapper news = new ReadOnlyBooleanWrapper();
    private Long nextBefore;
    private long latest;
    private int refreshes;

    FeedModel(Source source, Requests requests) {
        this.source = source;
        this.requests = requests;
    }

    /** Loads the feed from its beginning; what is shown stays until the answer. */
    void refresh() {
        int current = ++refreshes;
        state.set(State.LOADING);
        // The newest id first: a post published in between is then found by the next check.
        requests.run(() -> new First(source.latest(), source.posts(null)), first -> {
            if (current == refreshes) {
                latest = first.latest();
                news.set(false);
                posts.setAll(first.page().items());
                continueFrom(first.page());
            }
        }, error -> fail(current));
    }

    /** Loads the next portion, if there is one and it is not on its way. */
    void loadMore() {
        if (state.get() == State.MORE || state.get() == State.FAILED && nextBefore != null) {
            int current = refreshes;
            Long before = nextBefore;
            state.set(State.LOADING);
            requests.run(() -> source.posts(before), page -> {
                if (current == refreshes) {
                    posts.addAll(page.items());
                    continueFrom(page);
                }
            }, error -> fail(current));
        } else if (state.get() == State.FAILED) {
            refresh();
        }
    }

    /** Asks whether others have published something new. */
    void checkNews() {
        int current = refreshes;
        requests.run(source::latest, found -> {
            if (current == refreshes && found > latest) {
                news.set(true);
            }
        }, error -> { });
    }

    void published(Post post) {
        posts.add(0, post);
    }

    void deleted(Post post) {
        posts.removeIf(shown -> shown.id() == post.id());
    }

    private void continueFrom(PostPage page) {
        nextBefore = page.nextBefore();
        state.set(nextBefore == null ? State.END : State.MORE);
    }

    private void fail(int current) {
        if (current == refreshes) {
            state.set(State.FAILED);
        }
    }

    ObservableList<Post> posts() {
        return posts;
    }

    ReadOnlyObjectProperty<State> stateProperty() {
        return state.getReadOnlyProperty();
    }

    ReadOnlyBooleanProperty newsProperty() {
        return news.getReadOnlyProperty();
    }
}
