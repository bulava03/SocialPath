package com.socialpath.desktop.ui;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

class SignInE2eTest extends EndToEndTest {

    private static void signIn(Program program, String login, String password) {
        program.type("Login or phone number", login);
        program.type("Password", password);
        program.click("Sign in");
    }

    @Test
    void aNewUser_SignsUp_AndConfirmsThePhone() {
        String phone = phone();
        String lastName = letters();
        Program program = program(newFolder());
        program.click("Sign up");
        program.sees("Create your account");
        program.click("Sign up");
        program.sees("is required.");

        program.type("Login", unique("d"));
        program.type("Password", PASSWORD);
        program.type("First name", "Tester");
        program.type("Last name", lastName);
        program.choose("Phone number", "US");
        program.type("Number", phone);
        program.type("Email", unique("d") + "@example.com");
        program.click("Sign up");

        program.sees("Confirm your phone");
        program.type("Code", "000000".equals(code(phone)) ? "000001" : "000000");
        program.click("Confirm");
        program.sees("Wrong code. 4 attempts left.");
        program.type("Code", code(phone));
        program.click("Confirm");
        program.sees("Tester " + lastName);
        program.sees("No posts yet.");
    }

    @Test
    void aWrongPassword_IsRefused_AndAConfirmedPhoneSignsIn() {
        Someone anna = someone();
        Program program = program(newFolder());

        signIn(program, anna.login(), "wrong-password");
        program.sees("Incorrect login or password");
        signIn(program, anna.phone(), PASSWORD);
        program.sees(anna.name());
    }

    @Test
    void theSession_IsKeptBetweenStarts_UntilSigningOut() {
        Someone anna = someone();
        Path folder = newFolder();
        Program first = program(folder);
        signIn(first, anna.login(), PASSWORD);
        first.sees(anna.name());
        close(first);

        Program second = program(folder);
        second.sees(anna.name());
        second.menu("Log out");
        second.sees("Welcome back");
        close(second);

        program(folder).sees("Welcome back");
    }
}
