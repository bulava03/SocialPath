package com.socialpath.dto.api;

import com.socialpath.entity.Group;
import com.socialpath.entity.GroupCategory;
import com.socialpath.entity.User;

import java.time.Instant;

/**
 * A group's page.
 * @param id the group id
 * @param name the name
 * @param imageId the avatar's file id, or null
 * @param topic the topic as shown, or null
 * @param category the topic from the fixed list, or null
 * @param customCategory the owner's own topic, only with OTHER
 * @param description the description, or null
 * @param website an http(s) link, or null
 * @param owner who created the group; null when the account is gone
 * @param createdAt when it was created
 * @param memberCount how many members it has
 * @param role what the viewer is in the group
 */
public record GroupResponse(Long id, String name, String imageId, String topic, GroupCategory category,
                            String customCategory, String description, String website, UserSummary owner,
                            Instant createdAt, int memberCount, Role role) {

    /** What a user is in a group; each one may do all that the ones before it may. */
    public enum Role {
        /** Not in the group: may only read. */
        NONE,
        /** May publish. */
        MEMBER,
        /** May also delete posts and remove plain members. */
        ADMIN,
        /** May also appoint admins and edit the group. */
        OWNER;

        /**
         * The role of a user.
         * @param group the group
         * @param login the user
         * @return the highest role they have
         */
        public static Role of(Group group, String login) {
            if (group.isOwner(login)) {
                return OWNER;
            }
            if (group.isAdmin(login)) {
                return ADMIN;
            }
            return group.isMember(login) ? MEMBER : NONE;
        }
    }

    /**
     * Builds the page of a group for a viewer.
     * @param group the group
     * @param owner its owner's account, or null
     * @param viewer the signed-in user's login
     * @return the page
     */
    public static GroupResponse of(Group group, User owner, String viewer) {
        String imageId = group.getImageId();
        return new GroupResponse(group.getId(), group.getName(),
                imageId == null || imageId.isEmpty() ? null : imageId,
                group.getTopic(), group.getCategory(), group.getCustomCategory(), group.getDescription(),
                group.getWebsite(), owner == null ? null : UserSummary.from(owner),
                ApiTime.toInstant(group.getCreatedAt()),
                group.getMembers() == null ? 0 : group.getMembers().size(), Role.of(group, viewer));
    }
}
