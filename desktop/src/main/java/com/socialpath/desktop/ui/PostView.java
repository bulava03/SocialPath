package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Post;
import com.socialpath.desktop.model.Post.VideoStatus;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** A post, or a comment under it, with its replies. */
class PostView extends HBox {

    private static final double POST_AVATAR = 44;
    private static final double COMMENT_AVATAR = 34;
    /** Deeper comments are not moved further to the right: there would be no room for the text. */
    private static final int INDENTED = 7;

    private final FeedContext feed;
    private final Post post;
    private final int depth;
    private final Runnable onDeleted;
    private final StackPane media = new StackPane();
    private final FormMessage message = new FormMessage();
    private final RepliesView replies;
    private Composer reply;
    private Button reportButton;
    private ReportForm report;
    private ReactionPeople people;
    private VideoStatus videoStatus;

    /**
     * Creates the view.
     * @param feed what the feed shares
     * @param post the post or comment
     * @param depth 0 for a post, 1 for a comment to it, and so on
     * @param onDeleted removes this view after the post is deleted
     */
    PostView(FeedContext feed, Post post, int depth, Runnable onDeleted) {
        this.feed = feed;
        this.post = post;
        this.depth = depth;
        this.onDeleted = onDeleted;
        this.videoStatus = post.videoStatus();
        setSpacing(12);
        if (depth == 0) {
            getStyleClass().addAll("surface", "post");
        } else {
            getStyleClass().add("comment");
        }
        Session session = feed.session();
        Avatar avatar = new Avatar(depth == 0 ? POST_AVATAR : COMMENT_AVATAR, post.author().imageId(),
                session.images());
        avatar.setOnMouseClicked(event -> openAuthor());
        avatar.setStyle("-fx-cursor: hand;");

        replies = new RepliesView(feed, post, depth);
        VBox body = new VBox(4, author());
        if (!Ui.isBlank(post.text())) {
            body.getChildren().add(text());
        }
        if (!post.media().isEmpty()) {
            showMedia();
            body.getChildren().add(media);
        }
        body.getChildren().addAll(actions(), message);
        body.setMinWidth(0);
        HBox.setHgrow(body, Priority.ALWAYS);
        if (depth < INDENTED) {
            body.getChildren().add(replies);
            getChildren().addAll(avatar, body);
        } else {
            VBox column = new VBox(new HBox(12, avatar, body), replies);
            column.setMinWidth(0);
            HBox.setHgrow(column, Priority.ALWAYS);
            getChildren().add(column);
        }
    }

    private Node author() {
        var name = Ui.link(post.author().name(), this::openAuthor);
        name.getStyleClass().add("author");
        HBox line = new HBox(8, name, Ui.label(Ui.dateTime(post.createdAt()), "post-time"));
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }

    private void openAuthor() {
        feed.navigator().openUser(post.author().login());
    }

    private Label text() {
        Label text = Ui.label(post.text(), "post-text");
        MenuItem copy = new MenuItem("Copy text");
        copy.setOnAction(event -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(post.text());
            Clipboard.getSystemClipboard().setContent(content);
        });
        text.setContextMenu(new ContextMenu(copy));
        return text;
    }

    private HBox actions() {
        HBox actions = new HBox(4, new ReactionsBar(feed.session(), post.id(), post.reactions(), this::togglePeople,
                error -> message.error(error == null ? "" : error)), Ui.button("Reply", "quiet", this::toggleReply));
        if (feed.canDelete().test(post)) {
            Button delete = Ui.button("Delete", "quiet", this::delete);
            delete.getStyleClass().add("delete");
            actions.getChildren().add(delete);
        }
        if (!post.author().login().equals(feed.session().login())) {
            reportButton = Ui.button("Report", "quiet", this::toggleReport);
            actions.getChildren().add(reportButton);
        }
        // In line with the text above, as the first button's own padding would shift it.
        actions.setTranslateX(-10);
        return actions;
    }

    private void togglePeople() {
        if (people == null) {
            people = new ReactionPeople(feed, post.id());
            underMessage(people);
            return;
        }
        Ui.show(people, !people.isVisible());
        if (people.isVisible()) {
            people.reload();
        }
    }

    private void toggleReport() {
        if (report == null) {
            report = new ReportForm(feed.session(),
                    (reason, comment) -> feed.session().posts().report(post.id(), reason, comment), () -> {
                        reportButton.setText("Reported");
                        reportButton.setDisable(true);
                    });
            underMessage(report);
        } else {
            Ui.show(report, !report.isVisible());
        }
    }

    private void underMessage(Node form) {
        VBox body = (VBox) message.getParent();
        body.getChildren().add(body.getChildren().indexOf(message) + 1, form);
    }

    private void toggleReply() {
        if (reply == null) {
            reply = Composer.forReply(feed.session(),
                    (text, files) -> feed.session().posts().reply(post.id(), text, files), published -> {
                        Ui.show(reply, false);
                        replies.add(published);
                    });
            feed.composers().add(reply);
            underMessage(reply);
        } else {
            Ui.show(reply, !reply.isVisible());
        }
        if (reply.isVisible()) {
            reply.focusText();
        }
    }

    private void delete() {
        message.clear();
        setDisable(true);
        feed.session().run(() -> feed.session().posts().delete(post.id()), onDeleted, error -> {
            setDisable(false);
            message.error(error);
        });
    }

    private void showMedia() {
        if (videoStatus == null) {
            media.getChildren().setAll(new PhotoGrid(post.media(), feed.session().images()));
            return;
        }
        media.getChildren().setAll(switch (videoStatus) {
            case READY -> new VideoBox(post.media().getFirst(), feed.session());
            case PROCESSING -> videoNote("Video is processing…");
            case FAILED -> videoNote("This video could not be processed.", "failed");
        });
    }

    private static Label videoNote(String text, String... styles) {
        Label note = Ui.label(text, "video-note");
        note.getStyleClass().addAll(styles);
        note.setMaxWidth(Double.MAX_VALUE);
        return note;
    }

    /** Asks again about videos that are being converted, here and in the replies. */
    void checkVideos() {
        if (videoStatus == VideoStatus.PROCESSING) {
            feed.session().run(() -> feed.session().posts().post(post.id()), fresh -> {
                if (fresh.videoStatus() != videoStatus) {
                    videoStatus = fresh.videoStatus();
                    showMedia();
                }
            }, error -> { });
        }
        replies.checkVideos();
    }

    boolean isPlaying() {
        return !media.getChildren().isEmpty() && media.getChildren().getFirst() instanceof VideoBox video
                && video.isPlaying() || replies.isPlaying();
    }
}
