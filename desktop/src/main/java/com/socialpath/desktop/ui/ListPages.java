package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Group.Member;
import com.socialpath.desktop.model.Group.Role;
import com.socialpath.desktop.model.GroupSummary;
import com.socialpath.desktop.model.Person;
import com.socialpath.desktop.model.SearchResults;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/** The pages that are lists: friends, requests, groups, members, admins and search results. */
class ListPages {

    private static final double WIDTH = 1070;

    private final Session session;
    private final Navigator navigator;

    private record Members(Role mine, List<Member> all) {
    }

    ListPages(Session session, Navigator navigator) {
        this.session = session;
        this.navigator = navigator;
    }

    Page friends(String login) {
        return Page.of(session, () -> session.people().friends(login), friends ->
                list("Friends", friends.size(), () -> navigator.openUser(login),
                        ListCard.grid(people(friends), "No friends yet.")));
    }

    Page groups(String login) {
        return Page.of(session, () -> session.people().groups(login), groups ->
                list("Groups", groups.size(), () -> navigator.openUser(login),
                        ListCard.grid(groups(groups), "No groups yet.")));
    }

    Page friendRequests() {
        return Page.of(session, () -> session.people().friendRequests(), requests -> {
            List<ListCard> cards = requests.stream().map(person -> {
                ListCard card = ListCard.of(person, session, navigator);
                card.addAction("Accept", "action", () -> change(card,
                        () -> session.people().befriend(person.login())));
                card.addAction("Decline", "undo", () -> change(card,
                        () -> session.people().unfriend(person.login())));
                return card;
            }).toList();
            return list("Friend requests", requests.size(), () -> navigator.openUser(session.login()),
                    ListCard.grid(cards, "No friend requests."));
        });
    }

    Page members(long groupId) {
        return Page.of(session, () -> load(groupId), members ->
                list("Members", members.all().size(), () -> navigator.openGroup(groupId),
                        ListCard.grid(members.all().stream().map(member -> member(groupId, members.mine(), member))
                                .toList(), "No members yet.")));
    }

    Page admins(long groupId) {
        return Page.of(session, () -> load(groupId), members -> {
            List<ListCard> cards = members.all().stream().filter(member -> member.role().isAtLeast(Role.ADMIN))
                    .map(member -> {
                        ListCard card = ListCard.of(member.person(), session, navigator);
                        if (members.mine() == Role.OWNER && member.role() == Role.ADMIN) {
                            addDemote(card, groupId, member);
                        }
                        return card;
                    }).toList();
            return list("Admins", cards.size(), () -> navigator.openGroup(groupId),
                    ListCard.grid(cards, "No admins."));
        });
    }

    Page search(String text) {
        return Page.of(session, () -> session.people().search(text), found -> results(text, found));
    }

    private Node results(String text, SearchResults found) {
        SearchBar search = new SearchBar(navigator);
        search.setText(text);
        return column(search,
                section("People", found.people().size()),
                ListCard.grid(people(found.people()), "No people found."),
                section("Groups", found.groups().size()),
                ListCard.grid(groups(found.groups()), "No groups found."));
    }

    private Members load(long groupId) {
        return new Members(session.groups().group(groupId).role(), session.groups().members(groupId));
    }

    private ListCard member(long groupId, Role mine, Member member) {
        String login = member.person().login();
        ListCard card = ListCard.of(member.person(), session, navigator);
        if (mayRemove(mine, member.role())) {
            card.addAction("Remove from group", "undo", () -> change(card,
                    () -> session.groups().removeMember(groupId, login)));
        }
        if (mine == Role.OWNER && member.role() == Role.MEMBER) {
            card.addAction("Make admin", "soft", () -> change(card,
                    () -> session.groups().appointAdmin(groupId, login)));
        }
        if (mine == Role.OWNER && member.role() == Role.ADMIN) {
            addDemote(card, groupId, member);
        }
        return card;
    }

    static boolean mayRemove(Role mine, Role theirs) {
        return mine == Role.OWNER && theirs != Role.OWNER || mine == Role.ADMIN && theirs == Role.MEMBER;
    }

    private void addDemote(ListCard card, long groupId, Member member) {
        card.addAction("Remove from admins", "undo", () -> change(card,
                () -> session.groups().demoteAdmin(groupId, member.person().login())));
    }

    // Makes a change and shows the list anew.
    private void change(ListCard card, Runnable request) {
        card.setDisable(true);
        session.run(request, navigator::reload, error -> {
            card.setDisable(false);
            card.showError(error);
        });
    }

    private List<ListCard> people(List<Person> people) {
        return people.stream().map(person -> ListCard.of(person, session, navigator)).toList();
    }

    private List<ListCard> groups(List<GroupSummary> groups) {
        return groups.stream().map(group -> ListCard.of(group, session, navigator)).toList();
    }

    private static Node list(String title, int count, Runnable owner, Node cards) {
        HBox header = new HBox(Ui.button("Back", "soft", owner), Ui.label(title, "list-title"),
                Ui.label(String.valueOf(count), "list-count"));
        header.getStyleClass().addAll("surface", "list-header");
        return column(header, cards);
    }

    private static Node section(String title, int count) {
        HBox section = new HBox(10, Ui.label(title, "section-title"), Ui.label(String.valueOf(count), "list-count"));
        section.setAlignment(Pos.CENTER_LEFT);
        return section;
    }

    private static Node column(Node... parts) {
        VBox column = new VBox(16, parts);
        column.setMaxWidth(WIDTH);
        return column;
    }
}
