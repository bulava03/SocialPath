package com.socialpath.desktop.model;

import java.util.List;

/**
 * What a search found.
 * @param people the people
 * @param groups the groups
 */
public record SearchResults(List<Person> people, List<GroupSummary> groups) {
}
