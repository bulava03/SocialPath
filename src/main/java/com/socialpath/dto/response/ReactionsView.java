package com.socialpath.dto.response;

import com.socialpath.entity.ReactionKind;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The reactions to a post or comment, as one person sees them.
 * @param counts how many there are of each kind; kinds nobody has chosen are left out
 * @param mine the viewer's own, or null
 * @param open whether one can still react and see who has; after that only the numbers are left
 */
public record ReactionsView(Map<ReactionKind, Long> counts, ReactionKind mine, boolean open) {

    /** Nobody has reacted, and nobody can. */
    public static final ReactionsView NONE = new ReactionsView(Map.of(), null, false);

    public long getTotal() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * The kinds there are, for the row of small pictures.
     * @return the most frequent first
     */
    public List<ReactionKind> getKinds() {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<ReactionKind, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).toList();
    }

    /**
     * The numbers in words.
     * @return such as "Like: 2, Wow: 1"
     */
    public String getSummary() {
        return String.join(", ", getKinds().stream().map(kind -> kind.getLabel() + ": " + counts.get(kind)).toList());
    }
}
