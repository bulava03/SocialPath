package com.socialpath.dto.response;

import com.socialpath.entity.ReactionKind;

import java.util.List;

/**
 * A portion of the people who have reacted to a post or comment, the latest first.
 * @param people the people
 * @param nextBefore pass as "before" for the next portion; null when these are the last
 */
public record ReactionPeople(List<Person> people, Long nextBefore) {

    /**
     * Somebody who has reacted.
     * @param login the login
     * @param name the name to show
     * @param imageId the avatar's file id for /images/{id}, or null
     * @param kind the reaction
     */
    public record Person(String login, String name, String imageId, ReactionKind kind) {
    }
}
