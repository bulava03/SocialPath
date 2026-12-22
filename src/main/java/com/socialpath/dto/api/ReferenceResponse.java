package com.socialpath.dto.api;

import com.socialpath.entity.Country;
import com.socialpath.validation.PhoneNumbers;

import java.util.List;

/**
 * The fixed lists the forms offer.
 * @param countries the countries
 * @param phoneRegions the countries with their phone codes
 * @param groupCategories the group topics
 * @param contactVisibilities who can be allowed to see a contact
 */
public record ReferenceResponse(List<Country> countries, List<PhoneNumbers.Region> phoneRegions,
                                List<Option> groupCategories, List<Option> contactVisibilities) {

    /**
     * An entry of a list.
     * @param code what to send
     * @param label what to show
     * @param hint an explanation to show with it, or null
     */
    public record Option(String code, String label, String hint) {
    }
}
