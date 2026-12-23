package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.AccountApi;
import com.socialpath.desktop.api.AccountBlockedException;
import com.socialpath.desktop.api.ApiClient;
import com.socialpath.desktop.api.ApiException;
import com.socialpath.desktop.api.GroupsApi;
import com.socialpath.desktop.api.ModerationApi;
import com.socialpath.desktop.api.PeopleApi;
import com.socialpath.desktop.api.PostsApi;
import com.socialpath.desktop.api.RegistrationApi;
import com.socialpath.desktop.api.ThemeApi;
import com.socialpath.desktop.model.UserSummary;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** What the pages of a signed-in user share: who it is, the requests, and the pictures. */
class Session {

    private final ApiClient client;
    private final ObjectProperty<UserSummary> user;
    private final BackgroundTasks tasks;
    private final Consumer<String> browser;
    private final Runnable onEnded;
    private final Runnable onBlocked;
    private final PeopleApi people;
    private final PostsApi posts;
    private final GroupsApi groups;
    private final AccountApi account;
    private final ThemeApi theme;
    private final ModerationApi moderation;
    private final Images images;
    private final VideoFiles videos;
    private ThemeKeeper themes;
    private boolean ended;

    Session(ApiClient client, UserSummary user, BackgroundTasks tasks, Consumer<String> browser, Runnable onEnded,
            Runnable onBlocked) {
        this.client = client;
        this.user = new SimpleObjectProperty<>(user);
        this.tasks = tasks;
        this.browser = browser;
        this.onEnded = onEnded;
        this.onBlocked = onBlocked;
        people = new PeopleApi(client);
        posts = new PostsApi(client);
        groups = new GroupsApi(client);
        account = new AccountApi(client);
        theme = new ThemeApi(client);
        moderation = new ModerationApi(client);
        images = new Images(posts::image, tasks);
        videos = new VideoFiles(posts);
    }

    /**
     * Makes a request in the background.
     * @param request the request
     * @param onSuccess receives the result
     * @param onError receives a message for the user
     * @param <T> the type of the result
     */
    <T> void run(Callable<T> request, Consumer<T> onSuccess, Consumer<String> onError) {
        tasks.run(request, result -> {
            if (!ended) {
                onSuccess.accept(result);
            }
        }, error -> {
            if (ended) {
                return;
            }
            if (error instanceof ApiException refused && refused.getStatus() == ApiClient.UNAUTHORIZED) {
                end();
                onEnded.run();
                return;
            }
            if (error instanceof AccountBlockedException) {
                end();
                onBlocked.run();
                return;
            }
            onError.accept(Ui.messageOf(error));
        });
    }

    /**
     * Makes a request that returns nothing.
     * @param request the request
     * @param onSuccess runs after it
     * @param onError receives a message for the user
     */
    void run(Runnable request, Runnable onSuccess, Consumer<String> onError) {
        run(() -> {
            request.run();
            return true;
        }, done -> onSuccess.run(), onError);
    }

    /** Answers that are still on their way are ignored from now on. */
    void end() {
        ended = true;
        videos.clear();
    }

    /** Learns the new name and avatar after they have been changed. */
    void refreshUser() {
        run(client::me, user::set, error -> { });
    }

    void browse(String address) {
        browser.accept(address);
    }

    void browsePath(String path) {
        browser.accept(client.link(path));
    }

    ObjectProperty<UserSummary> userProperty() {
        return user;
    }

    String login() {
        return user.get().login();
    }

    PeopleApi people() {
        return people;
    }

    PostsApi posts() {
        return posts;
    }

    GroupsApi groups() {
        return groups;
    }

    AccountApi account() {
        return account;
    }

    ThemeApi theme() {
        return theme;
    }

    ModerationApi moderation() {
        return moderation;
    }

    ThemeKeeper themes() {
        return themes;
    }

    void setThemes(ThemeKeeper themes) {
        this.themes = themes;
    }

    RegistrationApi reference() {
        return new RegistrationApi(client);
    }

    Images images() {
        return images;
    }

    VideoFiles videos() {
        return videos;
    }
}
