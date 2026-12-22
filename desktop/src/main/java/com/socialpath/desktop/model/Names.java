package com.socialpath.desktop.model;

/** Puts names together the way the site shows them. */
final class Names {

    private Names() {
    }

    static String full(String first, String last) {
        return last == null || last.isBlank() ? first : first + " " + last;
    }
}
