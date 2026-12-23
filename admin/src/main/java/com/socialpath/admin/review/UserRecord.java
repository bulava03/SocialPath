package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * How often a user has been punished: what an administrator looks at before
 * deciding whether a warning by deletion is still enough. Decisions found
 * mistaken do not count.
 * @param deletions how many posts were deleted, ever
 * @param recentDeletions how many of them in the last six months
 * @param blocks how many blocks there were, ever
 * @param recentBlocks how many of them in the last six months
 * @param mistaken how many decisions were found mistaken and left out here
 * @param months the same six months by the calendar, the oldest first, which is not a whole one
 */
public record UserRecord(int deletions, int recentDeletions, int blocks, int recentBlocks, int mistaken,
                         List<Month> months) {

    private static final int MONTHS = 6;

    /**
     * A calendar month.
     * @param name its short name
     * @param deletions how many posts were deleted
     * @param blocks how many blocks were given
     */
    public record Month(String name, int deletions, int blocks) {

        public int getTotal() {
            return deletions + blocks;
        }
    }

    /**
     * Counts the decisions about a user.
     * @param decisions the decisions
     * @param now the current time, in UTC
     * @return the record
     */
    static UserRecord of(List<DecisionView> decisions, LocalDateTime now) {
        List<DecisionView> valid = decisions.stream().filter(each -> !each.mistaken()).toList();
        List<DecisionView> recent = valid.stream().filter(each -> each.madeAt().isAfter(now.minusMonths(MONTHS))).toList();
        List<Month> months = IntStream.rangeClosed(0, MONTHS).mapToObj(i -> YearMonth.from(now).minusMonths(MONTHS - i))
                .map(month -> {
                    Predicate<DecisionView> within = each -> YearMonth.from(each.madeAt()).equals(month);
                    return new Month(month.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                            count(recent, within.and(each -> !each.isBlock())), count(recent, within.and(DecisionView::isBlock)));
                }).toList();
        return new UserRecord(count(valid, each -> !each.isBlock()), count(recent, each -> !each.isBlock()),
                count(valid, DecisionView::isBlock), count(recent, DecisionView::isBlock),
                decisions.size() - valid.size(), months);
    }

    private static int count(List<DecisionView> decisions, Predicate<DecisionView> which) {
        return (int) decisions.stream().filter(which).count();
    }

    public boolean isClean() {
        return deletions + blocks == 0;
    }

    /**
     * The highest month, for the scale of the chart.
     * @return the number, at least 1
     */
    public int getHighest() {
        return Math.max(1, months.stream().mapToInt(Month::getTotal).max().orElse(1));
    }
}
