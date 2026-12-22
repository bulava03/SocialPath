package com.socialpath.desktop.ui;

import org.junit.jupiter.api.Test;

class SecurityE2eTest extends EndToEndTest {

    private static void changePassword(Program program, String old, String password, String repeated) {
        program.type("Old password", old);
        program.type("New password", password);
        program.type("Repeat new password", repeated);
        program.click("Save");
    }

    private Program another(Someone someone) {
        Program program = program(newFolder());
        program.type("Login or phone number", someone.login());
        program.type("Password", PASSWORD);
        program.click("Sign in");
        program.sees(someone.name());
        return program;
    }

    @Test
    void aNewPassword_SignsEveryOtherDeviceOut() {
        Someone anna = someone();
        Program first = program(anna);
        Program second = another(anna);

        first.menu("Security");
        changePassword(first, PASSWORD, "brand-new-pass", "brand-new-pas");
        first.sees("The new passwords do not match.");
        changePassword(first, "not-my-password", "brand-new-pass", "brand-new-pass");
        first.sees("The old password is incorrect.");
        changePassword(first, PASSWORD, "brand-new-pass", "brand-new-pass");
        first.sees("The password has been changed.");

        second.click("Reload");
        second.sees("Your session has ended.");
        second.type("Login or phone number", anna.login());
        second.type("Password", "brand-new-pass");
        second.click("Sign in");
        second.sees(anna.name());
    }

    @Test
    void anotherDevice_IsSignedOutFromTheList() {
        Someone anna = someone();
        Program first = program(anna);
        Program second = another(anna);

        first.menu("Security");
        first.click("Sessions");
        first.sees("This device");
        first.click("End");
        first.doesNotSee("Last active");

        second.click("Reload");
        second.sees("Your session has ended.");
    }

    @Test
    void aNewPhone_ReplacesTheOldOne_OnceItsCodeIsEntered() {
        String phone = phone();
        Program program = program(someone());
        program.menu("Personal information");
        program.type("Number", phone);
        program.click("Save");

        program.sees("Until then the number above stays.");
        program.type("Code from the SMS", code(phone));
        program.click("Confirm");
        program.sees("The number is confirmed.");
        program.sees("%s-%s-%s".formatted(phone.substring(0, 3), phone.substring(3, 6), phone.substring(6)));
    }

    @Test
    void aNewAddress_IsConfirmedByItsLink_AndThenSignsIn() {
        String address = unique("new") + "@example.com";
        Someone anna = someone();
        Program program = program(anna);
        program.menu("Personal information");
        program.type("Email", address);
        program.click("Save");
        program.sees("Not confirmed");
        program.sees(address);

        openLinkFor(address);
        program.click("I have opened the link");
        program.doesNotSee("Not confirmed");
        program.sees("Confirmed");

        program.menu("Log out");
        program.type("Login or phone number", address);
        program.type("Password", PASSWORD);
        program.click("Sign in");
        program.sees(anna.name());
    }
}
