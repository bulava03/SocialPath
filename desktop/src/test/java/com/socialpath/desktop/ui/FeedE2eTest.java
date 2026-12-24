package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.ReactionKind;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FeedE2eTest extends EndToEndTest {

    /** The browser tests' videos. */
    private static final Path FIXTURES = Path.of("..", "e2e", "fixtures");

    @Test
    void theOwner_Publishes_Replies_AndDeletes() {
        Program program = program(someone());
        program.sees("No posts yet.");
        program.click("Publish");
        program.sees("Write something or attach media!");

        program.type("What's new?", "First post");
        program.click("Publish");
        program.post("First post").click("Reply");
        program.post("First post").type("Write your comment here...", "First reply");
        program.post("First post").click("Publish");
        program.post("First post").sees("First reply");

        program.post("First reply").click("Delete");
        program.doesNotSee("First reply");
        program.post("First post").click("Delete");
        program.sees("No posts yet.");
    }

    @Test
    void aPost_IsReactedTo_AndTellsWhoHas() {
        Someone bob = someone();
        long id = bob.posts().publish(null, "Good news", List.of()).id();
        Someone anna = someone();
        Program program = program(anna);
        program.type("Search...", bob.name());
        program.click("Search");
        program.open(bob.name());

        Part post = program.post("Good news");
        post.click("Like");
        post.click("Reactions: Like: 1");
        post.sees(anna.name());
        assertEquals(ReactionKind.LIKE, anna.posts().post(id).reactions().mine());

        post.use(ReactionsBar.class, bar -> bar.react(ReactionKind.WOW));
        post.sees("Wow");
        assertEquals(1, bob.posts().post(id).reactions().total());
        post.click("Wow");
        post.sees("Like");
        assertEquals(0, bob.posts().post(id).reactions().total());
    }

    @Test
    void someonesPost_AndPage_AreReported() {
        Someone bob = someone();
        bob.posts().publish(null, "Buy my watches", List.of());
        Program program = program(someone());
        program.type("Search...", bob.name());
        program.click("Search");
        program.open(bob.name());

        Part post = program.post("Buy my watches");
        post.click("Report");
        post.choose("Reason", "OTHER");
        post.click("Send report");
        post.sees("Describe what is wrong.");
        post.choose("Reason", "SPAM");
        post.click("Send report");
        post.sees("Reported");

        program.click("Report user");
        program.click("Send report");
        program.doesNotSee("Report user");
    }

    @Test
    void aPhoto_IsPublishedAndShown() throws IOException {
        File photo = photo(Color.ORANGE);
        Program program = program(someone());
        program.use(Composer.class, composer -> composer.add(List.of(photo)));
        program.type("What's new?", "With a photo");
        program.click("Publish");

        program.post("With a photo").use(PhotoGrid.class, grid -> { });
        program.click("Reload");
        program.post("With a photo").use(PhotoGrid.class, grid -> { });
    }

    @Test
    void aPhoneVideo_IsConvertedAndPlayed() {
        File video = FIXTURES.resolve("clip.mov").toFile();
        Program program = program(someone());
        program.use(Composer.class, composer -> composer.add(List.of(video)));
        program.type("What's new?", "With a video");
        program.click("Publish");

        Part post = program.post("With a video");
        post.sees("Play video", 60_000);
        post.click("\u25b6  Play video");
        post.sees("Mute");
        post.doesNotSee("This video cannot be played here.");
    }

    @Test
    void theFeed_LoadsInPortions_WhileScrolling() {
        Someone anna = someone();
        for (int i = 1; i <= 45; i++) {
            anna.posts().publish(null, "Post number " + i + ".", List.of());
        }
        Program program = program(anna);
        program.sees("Post number 45.");
        assertEquals(0, program.count("Post number 1."));
        // One jump to the end is enough for each portion, as with the End key.
        program.scroll(1);
        program.sees("Post number 25.");
        program.scroll(1);
        program.sees("Post number 1.");
        assertEquals(1, program.count("Post number 25."));
    }

    @Test
    void olderReplies_OpenWithAButton() {
        Someone anna = someone();
        long post = anna.posts().publish(null, "Discussion", List.of()).id();
        for (int i = 1; i <= 13; i++) {
            anna.posts().reply(post, "Reply number " + i + ".", List.of());
        }
        Program program = program(anna);
        program.sees("Reply number 13.");
        assertEquals(0, program.count("Reply number 1."));

        program.click("Show the last 3 replies");
        program.sees("Reply number 1.");
        assertEquals(1, program.count("Reply number 13."));
    }

    @Test
    void visitors_Comment_ButDeleteOnlyTheirOwn() {
        Someone anna = someone();
        Someone bob = someone();
        anna.posts().publish(null, "Hello", List.of());
        Program program = program(bob);
        program.type("Search...", anna.name());
        program.click("Search");
        program.open(anna.name());

        program.post("Hello").click("Reply");
        program.post("Hello").type("Write your comment here...", "Hi, Anna");
        program.post("Hello").click("Publish");
        program.post("Hello").sees("Hi, Anna");
        assertEquals(1, program.count("Delete"));
    }

    @Test
    void aNewPostBySomeoneElse_AppearsByItself() {
        Someone anna = someone();
        Someone bob = someone();
        long group = anna.groups().create(Map.of("name", letters())).id();
        bob.groups().join(group);
        Program program = program(bob);
        program.click("Groups");
        program.sees("1");
        program.use(ListCard.class, card -> { });
        program.open(anna.groups().group(group).name());
        program.sees("No posts yet.");

        anna.posts().publish(group, "News from Anna", List.of());

        program.sees("News from Anna", 45_000);
    }
}
