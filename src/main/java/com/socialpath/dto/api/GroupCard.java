package com.socialpath.dto.api;

import com.socialpath.dto.response.GroupSearchResult;

/**
 * A group in a list.
 * @param id the group id
 * @param name the name
 * @param imageId the avatar's file id, or null
 * @param topic the topic as shown, or null
 * @param memberCount how many members it has
 */
public record GroupCard(String id, String name, String imageId, String topic, int memberCount) {

    /**
     * Converts a list item of the pages.
     * @param group the list item
     * @return the API form
     */
    public static GroupCard from(GroupSearchResult group) {
        String imageId = group.getImageId();
        return new GroupCard(group.getId(), group.getName(), imageId == null || imageId.isEmpty() ? null : imageId,
                group.getCategory(), group.getMemberCount());
    }
}
