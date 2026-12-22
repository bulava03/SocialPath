package com.socialpath.desktop.model;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A person in a list.
 * @param login the login
 * @param firstName the first name
 * @param lastName the last name, may be null
 * @param imageId the avatar's file id, or null
 * @param workplace the workplace, may be null
 * @param education the education, may be null
 * @param city the city, may be null
 * @param region the region, may be null
 * @param country the country, or null
 */
public record Person(String login, String firstName, String lastName, String imageId, String workplace,
                     String education, String city, String region, String country) {

    public String fullName() {
        return Names.full(firstName, lastName);
    }

    /**
     * City, region and country in one line.
     * @return the line, empty when nothing is known
     */
    public String place() {
        return Stream.of(city, region, country).filter(Objects::nonNull).filter(part -> !part.isBlank())
                .collect(Collectors.joining(", "));
    }
}
