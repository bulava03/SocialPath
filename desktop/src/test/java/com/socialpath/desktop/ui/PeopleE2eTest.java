package com.socialpath.desktop.ui;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PeopleE2eTest extends EndToEndTest {

    private static void find(Program program, String name) {
        program.type("Search...", name);
        program.click("Search");
        program.open(name);
    }

    @Test
    void aFriendRequest_IsSent_Accepted_AndTheFriendshipRemoved() {
        Someone anna = someone();
        Someone bob = someone();
        Program annas = program(anna);
        find(annas, bob.name());
        annas.click("Add friend");
        annas.sees("Cancel friend request");

        Program bobs = program(bob);
        bobs.click("Friend requests");
        bobs.card(anna.name()).click("Accept");
        bobs.sees("No friend requests.");
        bobs.menu("My page");
        bobs.click("Friends");
        bobs.open(anna.name());
        bobs.click("Remove from friends");
        bobs.sees("Add friend");

        annas.click("Reload");
        annas.sees("Add friend");
    }

    @Test
    void aDeclinedRequest_Disappears() {
        Someone anna = someone();
        Someone bob = someone();
        anna.people().befriend(bob.login());
        Program program = program(bob);
        program.click("Friend requests");
        program.card(anna.name()).click("Decline");
        program.sees("No friend requests.");
    }

    @Test
    void search_FindsOthers_ButNotTheSearcher_AndShowsNoAddress() {
        Someone anna = someone();
        Someone bob = someone();
        Program program = program(anna);
        program.type("Search...", bob.name().split(" ")[1] + " " + anna.name().split(" ")[1]);
        program.click("Search");
        program.card(bob.name()).sees(bob.name());
        program.card(bob.name()).doesNotSee("@");
        assertEquals(0, program.count(anna.name()));
    }

    @Test
    void theProfile_IsChanged_AndAWrongDateRefused() {
        Program program = program(someone());
        program.menu("Personal information");
        program.type("City", "Springfield");
        program.type("Day", "31");
        program.choose("Date of birth", "2");
        program.click("Save");
        program.sees("date");
        program.sees("About me");

        program.type("Day", "14");
        program.use(PersonForm.class, form -> form.lookupAll(".option-box").stream().map(OptionBox.class::cast)
                .filter(box -> box.getItems().stream().anyMatch(option -> "1998".equals(option.code())))
                .forEach(box -> box.select("1998")));
        program.click("Save");
        program.sees("14.02.1998");
        program.sees("Springfield");
    }

    @Test
    void anAvatar_IsShownOnThePageAndInTheHeader_AndCanBeRemoved() throws IOException {
        File photo = photo(Color.CRIMSON);
        Someone anna = someone();
        Program program = program(anna);
        program.menu("Personal information");
        program.use(AvatarPicker.class, picker -> picker.use(photo));
        program.click("Save");
        // The header, the card and the new post form.
        Part.await("three avatars", () -> program.avatars(Color.CRIMSON) == 3 ? true : null);
        close(program);

        Program again = program(anna);
        Part.await("three avatars", () -> again.avatars(Color.CRIMSON) == 3 ? true : null);
        again.menu("Personal information");
        again.click("Remove");
        again.click("Save");
        again.sees("No posts yet.");
        Part.await("no avatars", () -> again.avatars(Color.CRIMSON) == 0 ? true : null);
    }

    @Test
    void aGroup_IsCreated_Joined_AndManaged() {
        Someone anna = someone();
        Someone bob = someone();
        String name = letters();
        Program annas = program(anna);
        annas.menu("Create a group");
        annas.click("Create");
        annas.sees("Group name must not be empty.");
        annas.type("Group name", name);
        annas.choose("Topic", "OTHER");
        annas.type("Your topic", "Kite flying");
        annas.click("Create");
        annas.sees("Kite flying");
        annas.sees("1 member");

        Program bobs = program(bob);
        find(bobs, name);
        bobs.click("Join group");
        bobs.type("What's new?", "Hello, group");
        bobs.click("Publish");
        bobs.post("Hello, group").sees(bob.name());

        annas.click("Members");
        annas.card(bob.name()).click("Make admin");
        annas.card(bob.name()).click("Remove from admins");
        annas.card(bob.name()).click("Remove from group");
        annas.doesNotSee(bob.name());

        bobs.click("Reload");
        bobs.sees("Join group");
        assertEquals(0, bobs.count("Publish"));
    }

    @Test
    void theOwner_RenamesTheGroup() {
        Someone anna = someone();
        String name = letters();
        anna.groups().create(Map.of("name", name));
        Program program = program(anna);
        find(program, name);
        program.click("Manage group");
        program.type("Group name", name + " two");
        program.type("Description", "Every Sunday.");
        program.click("Save");
        program.sees(name + " two");
        program.sees("Every Sunday.");
    }
}
