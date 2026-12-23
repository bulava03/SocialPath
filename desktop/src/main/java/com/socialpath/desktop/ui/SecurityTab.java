package com.socialpath.desktop.ui;

/** The parts of the Settings page. */
enum SecurityTab {
    /** Changing the password. */
    PASSWORD("Password"),
    /** Confirming the phone number. */
    PHONE("Phone"),
    /** Confirming the email address. */
    EMAIL("Email"),
    /** Signed-in devices. */
    SESSIONS("Sessions"),
    /** Themes. */
    APPEARANCE("Appearance");

    private final String title;

    SecurityTab(String title) {
        this.title = title;
    }

    String title() {
        return title;
    }
}
