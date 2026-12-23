package com.socialpath.desktop.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

class ModerationE2eTest extends EndToEndTest {

    private static void decide(String login, String values) {
        database("INSERT INTO decisions (kind, reason, made_at, user_login, post_text, restorable_until, lifted_at) "
                + "SELECT " + values.replace("LOGIN", "'" + login + "'"));
    }

    private static void block(String login) {
        decide(login, "'BLOCK', 'ABUSE', UTC_TIMESTAMP(6), LOGIN, NULL, NULL, NULL");
        database("UPDATE users SET ban = '9999-12-31' WHERE login = '" + login + "'");
    }

    private static void answer(String login, String conclusion) {
        database("UPDATE appeals a JOIN decisions d ON d.id = a.decision_id SET a.status = 'OVERTURNED', a.conclusion = '"
                + conclusion + "', a.closed_at = UTC_TIMESTAMP(6), d.overturned_by = a.id, d.lifted_at = UTC_TIMESTAMP(6) "
                + "WHERE d.user_login = '" + login + "'; UPDATE users SET ban = NULL WHERE login = '" + login + "'");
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
    void aBlockedUser_Appeals_AndSignsInAgain() {
        Someone anna = someone();
        Program program = program(anna);
        program.sees(anna.name());
        block(anna.login());
        program.click("Reload");
        program.sees("Your session has ended.");

        program.type("Login or phone number", anna.login());
        program.type("Password", PASSWORD);
        program.click("Sign in");
        program.sees("This account is blocked.");
        program.click("Appeal");
        program.click("Send appeal");
        program.sees("Explain why the decision is wrong.");
        program.type("Why is the decision wrong?", "It was a joke");
        program.click("Send appeal");
        program.sees("The appeal is being considered.");
        program.sees("Your appeal: It was a joke");

        answer(anna.login(), "A joke indeed");
        program.click("Back to signing in");
        program.type("Login or phone number", anna.login());
        program.type("Password", PASSWORD);
        program.click("Sign in");
        program.sees("No posts yet.");
        program.menu("Administrators' decisions");
        program.sees("The decision was mistaken.");
        program.sees("A joke indeed");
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

        database("UPDATE decisions SET moot_at = UTC_TIMESTAMP(6) WHERE user_login = '" + anna.login() + "'");
        program.click("Reload");
        program.sees("This cannot be appealed against any more.");
    }
}
