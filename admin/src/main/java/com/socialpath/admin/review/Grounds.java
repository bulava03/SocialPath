package com.socialpath.admin.review;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * What a decision is based on: one of the usual reasons, and an explanation
 * in the administrator's own words.
 * @param reason the name of a {@link Reason} or a {@link BlockReason}
 * @param note the explanation, or null; there has to be one when the reason is OTHER
 */
public record Grounds(String reason, String note) {

    private static final int NOTE_LENGTH = 500;
    private static final String OTHER = "OTHER";

    /**
     * Checks what an administrator has filled in.
     * @param reason the reason
     * @param note the explanation, may be empty
     * @return the grounds
     */
    public static Grounds of(Enum<?> reason, String note) {
        String words = note == null || note.isBlank() ? null : note.strip();
        if (reason == null || words == null && OTHER.equals(reason.name())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explain the decision when no usual reason fits");
        }
        if (words != null && words.length() > NOTE_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The explanation is too long");
        }
        return new Grounds(reason.name(), words);
    }

    /**
     * Puts stored grounds into words.
     * @param block whether they are of a block
     * @return the reason with the explanation
     */
    String inWords(boolean block) {
        if (OTHER.equals(reason) && note != null) {
            return note;
        }
        String label = block ? BlockReason.valueOf(reason).getLabel() : Reason.valueOf(reason).getLabel();
        return note == null ? label : label + ": " + note;
    }
}
