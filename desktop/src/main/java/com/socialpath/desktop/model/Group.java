package com.socialpath.desktop.model;

import java.time.Instant;

/**
 * A group's page.
 * @param id the group id
 * @param name the name
 * @param imageId the avatar's file id, or null
 * @param topic the topic as shown, or null
 * @param category the code of the topic from the fixed list, or null
 * @param customCategory the owner's own topic, or null
 * @param description the description, or null
 * @param website a link, or null
 * @param owner who created it, null when the account is gone
 * @param createdAt when it was created
 * @param memberCount how many members it has
 * @param role what the signed-in user is in it
 */
public record Group(long id, String name, String imageId, String topic, String category, String customCategory,
                    String description, String website, UserSummary owner, Instant createdAt, int memberCount,
                    Role role) {

    /** What a user is in a group; the later, the more is allowed. */
    public enum Role {
        /** Not in the group. */
        NONE,
        /** May publish. */
        MEMBER,
        /** May delete posts and remove plain members. */
        ADMIN,
        /** May do everything. */
        OWNER;

        public boolean isAtLeast(Role other) {
            return compareTo(other) >= 0;
        }
    }

    /**
     * A member in the group's list.
     * @param person who it is
     * @param role what they are in the group
     */
    public record Member(Person person, Role role) {
    }
}
