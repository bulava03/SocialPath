package com.socialpath.dto.api;

import java.util.List;

/**
 * What a search found.
 * @param people the people
 * @param groups the groups
 */
public record SearchResponse(List<PersonCard> people, List<GroupCard> groups) {
}
