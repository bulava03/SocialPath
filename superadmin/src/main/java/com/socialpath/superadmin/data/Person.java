package com.socialpath.superadmin.data;

/**
 * A user of the site.
 * @param login the login
 * @param name the full name
 */
public record Person(String login, String name) {
}
