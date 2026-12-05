package com.example.listings;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

// The controller test only checks one average; these pin down the edge cases of the math itself.
class ListingStatsTest {

    private static Listing rent(int monthlyRent) {
        Listing l = new Listing();
        l.setAddress("1 Test St");
        l.setMonthlyRent(monthlyRent);
        return l;
    }

    @Test
    void noListingsMeansACountOfZeroAndNoRents() {
        assertThat(ListingStats.of(List.of())).isEqualTo(new ListingStats(0, null, null, null));
    }

    @Test
    void oneListingIsItsOwnMinMaxAndAverage() {
        assertThat(ListingStats.of(List.of(rent(1200)))).isEqualTo(new ListingStats(1, 1200, 1200, 1200.0));
    }

    @Test
    void averageIsRoundedToTheNearestCent() {
        // 3002 / 3 = 1000.666..., which should show as 1000.67, not 1000.66
        ListingStats stats = ListingStats.of(List.of(rent(1000), rent(1001), rent(1001)));
        assertThat(stats.averageRent()).isEqualTo(1000.67);
    }

    @Test
    void freeListingsCountTowardTheMinimum() {
        // A rent of 0 (e.g. a room in exchange for work) must not be skipped as "missing".
        ListingStats stats = ListingStats.of(List.of(rent(0), rent(800)));
        assertThat(stats.minRent()).isZero();
        assertThat(stats.averageRent()).isEqualTo(400.0);
    }

    @Test
    void manyHighRentsDoNotOverflowTheTotal() {
        // 3,000 listings at Integer.MAX_VALUE would overflow an int sum; the long total keeps the average exact.
        List<Listing> pricey = Collections.nCopies(3_000, rent(Integer.MAX_VALUE));
        assertThat(ListingStats.of(pricey).averageRent()).isEqualTo((double) Integer.MAX_VALUE);
    }
}
