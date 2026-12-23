package com.socialpath.desktop.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

class ModerationE2eTest extends EndToEndTest {

    private static void decide(String login, String values) {
        database("INSERT INTO decisions (kind, reason, made_at, user_login, post_text, restorable_until, lifted_at) "
                + "SELECT " + values.replace("LOGIN", "'" + login + "'"));
    }

    /**
     * Blocks a user.
     * @param login the user
     * @param until the end as SQL, or NULL
     */
    private static void block(String login, String until) {
        database("INSERT INTO decisions (kind, reason, made_at, user_login, blocked_until) VALUES ('BLOCK', 'REPEATED', "
                + "UTC_TIMESTAMP(6), '" + login + "', " + until + "); UPDATE users SET ban = COALESCE(" + until
                + ", '9999-12-31') WHERE login = '" + login + "'");
    }

    /** Answers the open appeal against the block. */
    private static void answer(String login, String verdict, String conclusion) {
        boolean mistaken = verdict.equals("OVERTURNED");
        database("UPDATE appeals a JOIN decisions d ON d.id = a.decision_id SET a.status = '" + verdict
                + "', a.conclusion = '" + conclusion + "', a.closed_at = UTC_TIMESTAMP(6)"
                + (mistaken ? ", d.overturned_by = a.id, d.lifted_at = UTC_TIMESTAMP(6)" : "")
                + " WHERE d.user_login = '" + login + "' AND a.status = 'OPEN'"
                + (mistaken ? "; UPDATE users SET ban = NULL WHERE login = '" + login + "'" : ""));
    }

    private static void appeal(Program program, String text) {
        program.type("Why is the decision wrong?", text);
        program.click("Send appeal");
        program.sees("The appeal is being considered.");
    }

    @Test
    void sentReports_AreFollowed() {
        Someone bob = someone();
        Someone anna = someone();
        long post = bob.posts().publish(null, "Buy my watches", List.of()).id();
        anna.posts().report(post, "SPAM", "Not again");
        anna.people().report(bob.login(), "ABUSE", "");
        Program program = program(anna);
        program.menu("My reports");
        program.sees("A post of " + bob.name());
        program.sees("Buy my watches");
        program.sees("Your comment: Not again");
        program.sees("Being considered");

        database("UPDATE reports SET outcome = 'PARENT_GONE', closed_at = UTC_TIMESTAMP(6) WHERE post_ref = " + post);
        program.click("Reload");
        program.sees("Closed: the post or comment it was under has been deleted");
        program.click("About " + bob.name());
        program.sees("Report user");
    }

    @Test
    void aBlockWithoutAnEnd_IsAppealedAgainstTwice_AndLeavesOnlyItself() {
        Someone anna = someone();
        Program program = program(anna);
        program.sees(anna.name());
        block(anna.login(), "NULL");
        program.click("Reload");
        program.sees("Your account is blocked permanently");
        program.sees("The block has no end, and everything you have written is deleted.");
        program.click("Appeal");
        program.sees("Found right by 1 of 3 administrators.");
        program.click("Send appeal");
        program.sees("Explain why the decision is wrong.");
        appeal(program, "It was a joke");

        answer(anna.login(), "UPHELD", "It was not");
        program.click("Decisions");
        program.click("Appeal once more");
        appeal(program, "It really was");
        answer(anna.login(), "UPHELD", "It really was not");
        program.click("My reports");
        program.sees("Three administrators have considered this decision");
        program.sees("It really was not");
        program.doesNotSee("Administrators' decisions");
        close(program);

        // Signing in still works, and leads here.
        Program again = program(newFolder());
        again.type("Login or phone number", anna.login());
        again.type("Password", PASSWORD);
        again.click("Sign in");
        again.sees("Your account is blocked permanently");
        again.click("Log out");
        again.sees("Welcome back");
    }

    @Test
    void aBlockWithAnEnd_IsLiftedByAnAppeal() {
        Someone anna = someone();
        block(anna.login(), "'2999-01-05 10:30'");
        Program program = program(anna);
        program.sees("Your account is blocked until 5 January 2999, 10:30 (UTC)");
        program.sees("After that the account opens by itself.");
        program.click("Appeal");
        appeal(program, "It was a joke");
        answer(anna.login(), "OVERTURNED", "A joke indeed");
        program.click("Decisions");
        program.sees("No posts yet.");
        program.menu("Administrators' decisions");
        program.sees("The decision was mistaken.");
        program.sees("A joke indeed");
    }

    @Test
    void theBell_CountsNotifications_UntilTheyAreRead() {
        Someone anna = someone();
        decide(anna.login(), "'DELETE_POST', 'SPAM', UTC_TIMESTAMP(6), LOGIN, 'My watches', '2999-01-01', NULL");
        database("INSERT INTO notifications (user_login, kind, decision_id, created_at) SELECT user_login, 'POST_DELETED', "
                + "id, UTC_TIMESTAMP(6) FROM decisions WHERE user_login = '" + anna.login() + "'");
        Program program = program(anna);
        Part.await("one notification", () -> program.count("1") == 1 ? true : null);
        program.click("Notifications");
        program.sees("My watches");
        Part.await("no notifications", () -> program.count("1") == 0 ? true : null);
        program.click("Appeal");
        program.sees("It can be restored until");
        appeal(program, "They are my own");
        program.click("Notifications");
        program.sees("My watches");
        program.doesNotSee("Appeal");
        program.click("Your post or comment was deleted by an administrator");
        program.sees("The appeal is being considered.");
    }

    @Test
    void aDeletedPost_IsAppealedAgainst_UnlessThereIsNothingToRestore() {
        Someone anna = someone();
        decide(anna.login(), "'DELETE_POST', 'SPAM', UTC_TIMESTAMP(6), LOGIN, 'My watches', '2999-01-01', NULL");
        Program program = program(anna);
        program.menu("Administrators' decisions");
        program.sees("Your post was deleted");
        program.sees("My watches");
        program.sees("It can be restored until");
        program.sees("Appeal");

        database("UPDATE decisions SET moot_at = UTC_TIMESTAMP(6), moot_reason = 'PARENT_FINAL' WHERE user_login = '" + anna.login() + "'");
        program.click("Reload");
        program.sees("This cannot be appealed against any more.");
        program.sees("Three administrators have agreed");
    }
}
