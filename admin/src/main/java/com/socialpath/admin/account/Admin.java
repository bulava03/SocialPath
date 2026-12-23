package com.socialpath.admin.account;

/**
 * The administrator who is signed in.
 * @param login their login
 * @param name their full name
 */
public record Admin(String login, String name) {
}
