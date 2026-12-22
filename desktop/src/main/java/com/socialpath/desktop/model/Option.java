package com.socialpath.desktop.model;

/**
 * An entry of a list to choose from.
 * @param code what is sent to the server
 * @param label what is shown
 * @param hint an explanation shown beside the list, or null
 */
public record Option(String code, String label, String hint) {

    @Override
    public String toString() {
        return label;
    }
}
