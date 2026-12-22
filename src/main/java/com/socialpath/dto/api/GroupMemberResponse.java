package com.socialpath.dto.api;

/**
 * A member in a group's list.
 * @param person who it is
 * @param role MEMBER, ADMIN or OWNER
 */
public record GroupMemberResponse(PersonCard person, GroupResponse.Role role) {
}
