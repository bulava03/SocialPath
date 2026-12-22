package com.socialpath.desktop.model;

import java.util.List;

/**
 * The lists the forms offer.
 * @param countries the countries
 * @param phoneRegions the countries with their phone codes
 * @param groupCategories the group topics
 * @param contactVisibilities who can be allowed to see a contact
 */
public record Reference(List<Country> countries, List<Option> phoneRegions, List<Option> groupCategories,
                        List<Option> contactVisibilities) {

    /**
     * A country.
     * @param code the ISO code
     * @param name the name
     */
    public record Country(String code, String name) {
    }

    /**
     * The countries as a list to choose from.
     * @return the entries
     */
    public List<Option> countryOptions() {
        return countries.stream().map(country -> new Option(country.code(), country.name(), null)).toList();
    }
}
