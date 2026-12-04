package com.example.listings;

import java.util.List;

// A quick summary of the listings that match a search, e.g. "12 places, rent from 850 to 1600, about 1180 on average".
// With no matches the count is 0 and the rent fields are null (there is no cheapest of nothing).
public record ListingStats(long count, Integer minRent, Integer maxRent, Double averageRent) {

    static ListingStats of(List<Listing> listings){
        if (listings.isEmpty()){
            return new ListingStats(0, null, null, null);
        }
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        long total = 0;
        for (Listing listing : listings){
            int rent = listing.getMonthlyRent();
            min = Math.min(min, rent);
            max = Math.max(max, rent);
            total += rent;
        }
        // Rounded to cents so the JSON doesn't show 1183.3333333333333
        double average = Math.round(total * 100.0 / listings.size()) / 100.0;
        return new ListingStats(listings.size(), min, max, average);
    }
}
