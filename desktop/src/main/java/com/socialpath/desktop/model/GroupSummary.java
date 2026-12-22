package com.socialpath.desktop.model;

/**
 * A group in a list.
 * @param id the group id
 * @param name the name
 * @param imageId the avatar's file id, or null
 * @param topic the topic, or null
 * @param memberCount how many members it has
 */
public record GroupSummary(long id, String name, String imageId, String topic, int memberCount) {

    /**
     * The topic and the size in one line.
     * @return the line
     */
    public String about() {
        return (topic == null ? "" : topic + " · ") + members(memberCount);
    }

    /**
     * The size of a group in words.
     * @param count how many members
     * @return the words
     */
    public static String members(int count) {
        return count + (count == 1 ? " member" : " members");
    }
}
