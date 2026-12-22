package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Group;
import com.socialpath.desktop.model.Group.Role;
import com.socialpath.desktop.model.GroupSummary;
import com.socialpath.desktop.model.PostPage;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** A group's page: the card about the group beside its feed. */
final class GroupPage {

    private final Session session;
    private final Navigator navigator;

    private GroupPage(Session session, Navigator navigator) {
        this.session = session;
        this.navigator = navigator;
    }

    static Page of(Session session, Navigator navigator, long groupId) {
        Page page = new Page(session);
        GroupPage builder = new GroupPage(session, navigator);
        page.load(() -> session.groups().group(groupId), group -> builder.content(group, page));
        return page;
    }

    private Node content(Group group, Page page) {
        FeedModel model = new FeedModel(new FeedModel.Source() {
            @Override
            public PostPage posts(Long before) {
                return session.posts().ofGroup(group.id(), before);
            }

            @Override
            public long latest() {
                return session.posts().latestOfGroup(group.id());
            }
        }, session::run);
        FeedContext feed = new FeedContext(session, navigator, post -> group.role().isAtLeast(Role.ADMIN)
                || post.author().login().equals(session.login()));

        VBox right = new VBox(16, new SearchBar(navigator));
        if (group.role().isAtLeast(Role.MEMBER)) {
            Composer composer = Composer.forPost(session,
                    (text, media) -> session.posts().publish(group.id(), text, media), model::published);
            feed.composers().add(composer);
            right.getChildren().add(composer);
        }
        right.getChildren().add(new FeedView(feed, model, page));
        return new TwoColumns(card(group), right);
    }

    private SideCard card(Group group) {
        HBox stats = new HBox(8);
        stats.setAlignment(Pos.CENTER);
        if (group.topic() != null) {
            stats.getChildren().add(Ui.label(group.topic(), "topic"));
        }
        stats.getChildren().add(Ui.label(GroupSummary.members(group.memberCount()), "muted"));
        SideCard card = new SideCard(session, group.imageId(), group.name(), stats);
        if (!Ui.isBlank(group.description())) {
            Label description = Ui.label(group.description(), "fact-value");
            description.setMaxWidth(Double.MAX_VALUE);
            card.getChildren().add(card.getChildren().indexOf(stats) + 1, description);
        }
        if (group.website() != null) {
            var website = Ui.link(group.website(), () -> session.browse(group.website()));
            website.setWrapText(true);
            card.fact("Website", website);
        }
        if (group.owner() != null) {
            card.fact("Created by", Ui.link(group.owner().fullName(),
                    () -> navigator.openUser(group.owner().login())));
        }
        card.fact("Created", Ui.date(group.createdAt()));

        if (group.role() == Role.OWNER) {
            card.button("Manage group", "nav", () -> navigator.openGroupForm(group.id()));
        }
        card.button("Members", "nav", () -> navigator.openMembers(group.id()));
        card.button("Admins", "nav", () -> navigator.openAdmins(group.id()));
        if (group.role() == Role.NONE) {
            card.request("Join group", "action", () -> session.groups().join(group.id()), navigator::reload);
        } else if (group.role() != Role.OWNER) {
            card.request("Leave group", "undo", () -> session.groups().leave(group.id()), navigator::reload);
        }
        return card;
    }
}
