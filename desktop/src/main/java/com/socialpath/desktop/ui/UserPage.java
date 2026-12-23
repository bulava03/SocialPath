package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.ContactVisibility;
import com.socialpath.desktop.model.PostPage;
import com.socialpath.desktop.model.Profile;
import com.socialpath.desktop.model.Profile.Contact;
import javafx.scene.Node;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A user's page: the profile beside the feed. */
final class UserPage {

    private static final Map<ContactVisibility, String> VISIBILITY = Map.of(
            ContactVisibility.EVERYONE, "Everyone",
            ContactVisibility.FRIENDS, "Friends only",
            ContactVisibility.NOBODY, "Only me");

    private final Session session;
    private final Navigator navigator;

    private UserPage(Session session, Navigator navigator) {
        this.session = session;
        this.navigator = navigator;
    }

    static Page of(Session session, Navigator navigator, String login) {
        Page page = new Page(session);
        UserPage builder = new UserPage(session, navigator);
        page.load(() -> session.people().profile(login), profile -> builder.content(profile, page));
        return page;
    }

    private Node content(Profile profile, Page page) {
        boolean own = profile.login().equals(session.login());
        FeedModel model = new FeedModel(new FeedModel.Source() {
            @Override
            public PostPage posts(Long before) {
                return session.posts().ofUser(profile.login(), before);
            }

            @Override
            public long latest() {
                return session.posts().latestOfUser(profile.login());
            }
        }, session::run);
        FeedContext feed = new FeedContext(session, navigator,
                post -> own || post.author().login().equals(session.login()));

        VBox right = new VBox(16, new SearchBar(navigator));
        if (own) {
            Composer composer = Composer.forPost(session,
                    (text, media) -> session.posts().publish(null, text, media), model::published);
            feed.composers().add(composer);
            right.getChildren().add(composer);
        }
        right.getChildren().add(new FeedView(feed, model, page));
        return new TwoColumns(card(profile, own), right);
    }

    private SideCard card(Profile profile, boolean own) {
        SideCard card = new SideCard(session, profile.imageId(), profile.fullName());
        if (profile.phone() != null) {
            List<Node> lines = contact(profile.phone(), own);
            card.fact("Phone", lines.toArray(Node[]::new));
        }
        if (profile.email() != null) {
            List<Node> lines = contact(profile.email(), own);
            if (own && !profile.email().confirmed()) {
                lines.add(Ui.label("Not confirmed yet: it cannot be used to sign in or shown to others.", "warning"));
                lines.add(Ui.link("Confirm it in Settings",
                        () -> navigator.openSecurity(SecurityTab.EMAIL)));
            }
            card.fact("Email", lines.toArray(Node[]::new));
        }
        card.fact("Date of birth", profile.dateOfBirth() == null ? null : Ui.DATE.format(profile.dateOfBirth()));
        card.fact("Country", profile.country());
        card.fact("Region", profile.region());
        card.fact("City", profile.city());
        card.fact("Education", profile.education());
        card.fact("Workplace", profile.workplace());

        card.button("Groups", "nav", () -> navigator.openGroups(profile.login()));
        card.button("Friends", "nav", () -> navigator.openFriends(profile.login()));
        if (own) {
            card.button("Friend requests", "nav", navigator::openFriendRequests);
        } else {
            addFriendship(card, profile);
            card.report((reason, comment) -> session.people().report(profile.login(), reason, comment));
        }
        return card;
    }

    private static List<Node> contact(Contact contact, boolean own) {
        List<Node> lines = new ArrayList<>();
        lines.add(Ui.label(contact.value(), "fact-value"));
        if (own) {
            lines.add(Ui.label(contact.confirmed() ? "(" + VISIBILITY.get(contact.visibility()) + ")"
                    : "(Only me until confirmed)", "form-hint"));
        }
        return lines;
    }

    private void addFriendship(SideCard card, Profile profile) {
        Runnable befriend = () -> session.people().befriend(profile.login());
        Runnable unfriend = () -> session.people().unfriend(profile.login());
        switch (profile.friendship()) {
            case NONE -> card.request("Add friend", "action", befriend, navigator::reload);
            case REQUEST_SENT -> card.request("Cancel friend request", "undo", unfriend, navigator::reload);
            case REQUEST_RECEIVED -> {
                card.request("Accept friend request", "action", befriend, navigator::reload);
                card.request("Decline friend request", "undo", unfriend, navigator::reload);
            }
            case FRIENDS -> card.request("Remove from friends", "undo", unfriend, navigator::reload);
        }
    }
}
