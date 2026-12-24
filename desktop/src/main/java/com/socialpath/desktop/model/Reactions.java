package com.socialpath.desktop.model;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The reactions to a post or comment.
 * @param counts how many there are of each kind; kinds nobody has chosen are left out
 * @param mine the user's own, or null
 * @param open whether one can still react and see who has; after that only the numbers are left
 */
public record Reactions(Map<ReactionKind, Long> counts, ReactionKind mine, boolean open) {

    /**
     * Somebody who has reacted.
     * @param login the login
     * @param name the name to show
     * @param imageId the avatar's file id, or null
     * @param kind the reaction
     */
    public record Person(String login, String name, String imageId, ReactionKind kind) {
    }

    /**
     * A portion of the people who have reacted, the latest first.
     * @param people the people
     * @param nextBefore where the next portion starts, or null when these are the last
     */
    public record People(List<Person> people, Long nextBefore) {
    }

    public long total() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * The kinds there are.
     * @return the most frequent first
     */
    public List<ReactionKind> kinds() {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<ReactionKind, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).toList();
    }

    /**
     * The numbers in words.
     * @return such as "Like: 2, Wow: 1"
     */
    public String summary() {
        return kinds().stream().map(kind -> kind.label() + ": " + counts.get(kind)).collect(Collectors.joining(", "));
    }
}
