package com.example.listings;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ListingController.class)
class ListingControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ListingRepository repository;

    private static Listing listing(String address, int rent, int bedrooms) {
        Listing l = new Listing();
        l.setAddress(address);
        l.setMonthlyRent(rent);
        l.setBedrooms(bedrooms);
        return l;
    }

    // Which rows a filter matches is covered by ListingRepositoryTest against a real database;
    // here we only check the controller passes the result and the sort order through.
    @SuppressWarnings("unchecked")
    private static Specification<Listing> anySpec() {
        return any(Specification.class);
    }

    @Test
    void getReturnsAllListingsWithoutFilter() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class))).thenReturn(List.of(
                listing("75 Laurier Ave E", 950, 1),
                listing("200 Rideau St", 1400, 2)));

        mvc.perform(get("/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getFiltersByMaxRent() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class)))
                .thenReturn(List.of(listing("75 Laurier Ave E", 950, 1)));

        mvc.perform(get("/listings").param("maxRent", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].monthlyRent").value(950));
    }

    @Test
    void postCreatesListingAndPointsToIt() throws Exception {
        when(repository.save(any(Listing.class))).thenAnswer(inv -> {
            Listing saved = inv.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        mvc.perform(post("/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"75 Laurier Ave E\",\"monthlyRent\":950,\"bedrooms\":1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/listings/7"))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.address").value("75 Laurier Ave E"));
    }

    private void expectRejected(String json, String field, String message) throws Exception {
        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).value(message));
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void postRejectsNegativeRent() throws Exception {
        expectRejected("{\"address\":\"Nowhere\",\"monthlyRent\":-5,\"bedrooms\":1}",
                "monthlyRent", "monthlyRent cannot be negative");
    }

    @Test
    void postRejectsMissingRentAndBedrooms() throws Exception {
        // Before, an address alone was saved as a free listing with 0 bedrooms.
        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"75 Laurier Ave E\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.monthlyRent").value("monthlyRent is required"))
                .andExpect(jsonPath("$.errors.bedrooms").value("bedrooms is required"));
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void postRejectsNullRent() throws Exception {
        expectRejected("{\"address\":\"75 Laurier Ave E\",\"monthlyRent\":null,\"bedrooms\":1}",
                "monthlyRent", "monthlyRent is required");
    }

    @Test
    void postAcceptsZeroRentWhenItIsSent() throws Exception {
        when(repository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));
        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"Free room\",\"monthlyRent\":0,\"bedrooms\":0}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.monthlyRent").value(0));
    }

    @Test
    void postRejectsNegativeBedrooms() throws Exception {
        expectRejected("{\"address\":\"75 Laurier Ave E\",\"monthlyRent\":950,\"bedrooms\":-1}",
                "bedrooms", "bedrooms cannot be negative");
    }

    @Test
    void postRejectsBlankAddress() throws Exception {
        expectRejected("{\"address\":\"   \",\"monthlyRent\":950,\"bedrooms\":1}",
                "address", "address is required");
    }

    @Test
    void postRejectsMissingAddress() throws Exception {
        expectRejected("{\"monthlyRent\":950,\"bedrooms\":1}",
                "address", "address is required");
    }

    @Test
    void postRejectsTooLongAddress() throws Exception {
        String longAddress = "a".repeat(201);
        expectRejected("{\"address\":\"" + longAddress + "\",\"monthlyRent\":950,\"bedrooms\":1}",
                "address", "address must be at most 200 characters");
    }

    @Test
    void postReportsEveryInvalidField() throws Exception {
        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"\",\"monthlyRent\":-1,\"bedrooms\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void getByIdReturnsListing() throws Exception {
        when(repository.findById(1L)).thenReturn(Optional.of(listing("75 Laurier Ave E", 950, 1)));

        mvc.perform(get("/listings/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bedrooms").value(1));
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        mvc.perform(get("/listings/99")).andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesListing() throws Exception {
        when(repository.existsById(1L)).thenReturn(true);

        mvc.perform(delete("/listings/1")).andExpect(status().isNoContent());
        verify(repository).deleteById(1L);
    }

    @Test
    void deleteReturns404WhenMissing() throws Exception {
        when(repository.existsById(99L)).thenReturn(false);

        mvc.perform(delete("/listings/99")).andExpect(status().isNotFound());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void putUpdatesExistingListing() throws Exception {
        Listing existing = listing("75 Laurier Ave E", 950, 1);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"75 Laurier Ave E\",\"monthlyRent\":1000,\"bedrooms\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyRent").value(1000))
                .andExpect(jsonPath("$.bedrooms").value(2));
    }

    @Test
    void putReturns404WhenMissing() throws Exception {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        mvc.perform(put("/listings/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"Somewhere\",\"monthlyRent\":900,\"bedrooms\":1}"))
                .andExpect(status().isNotFound());
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void putRejectsInvalidChanges() throws Exception {
        mvc.perform(put("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"\",\"monthlyRent\":-1,\"bedrooms\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.address").value("address is required"))
                .andExpect(jsonPath("$.errors.monthlyRent").value("monthlyRent cannot be negative"));
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void putWithoutRentKeepsTheListingAsItWas() throws Exception {
        Listing existing = listing("75 Laurier Ave E", 950, 1);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        mvc.perform(put("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"75 Laurier Ave E\",\"bedrooms\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.monthlyRent").value("monthlyRent is required"));
        verify(repository, never()).save(any(Listing.class));
        assertThat(existing.getMonthlyRent()).isEqualTo(950);
    }

    private Listing storedListing() {
        Listing existing = listing("75 Laurier Ave E", 950, 1);
        existing.setAvailableFrom(LocalDate.of(2027, 1, 1));
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));
        return existing;
    }

    @Test
    void patchChangesOnlyTheFieldsSent() throws Exception {
        storedListing();

        mvc.perform(patch("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monthlyRent\":1000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyRent").value(1000))
                .andExpect(jsonPath("$.address").value("75 Laurier Ave E"))
                .andExpect(jsonPath("$.bedrooms").value(1))
                .andExpect(jsonPath("$.availableFrom").value("2027-01-01"));
    }

    @Test
    void patchWithNullAvailableFromMakesItAvailableNow() throws Exception {
        Listing existing = storedListing();

        mvc.perform(patch("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableFrom\":null,\"bedrooms\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bedrooms").value(2));
        assertThat(existing.getAvailableFrom()).isNull();
    }

    @Test
    void patchUsesTheSameRulesAsPostAndSavesNothingWhenWrong() throws Exception {
        Listing existing = storedListing();

        mvc.perform(patch("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"\",\"monthlyRent\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.address").value("address is required"))
                .andExpect(jsonPath("$.errors.monthlyRent").value("monthlyRent cannot be negative"));
        verify(repository, never()).save(any(Listing.class));
        assertThat(existing.getMonthlyRent()).isEqualTo(950);
        assertThat(existing.getAddress()).isEqualTo("75 Laurier Ave E");
    }

    @Test
    void patchRejectsWrongTypes() throws Exception {
        storedListing();

        mvc.perform(patch("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bedrooms\":\"two\",\"monthlyRent\":950.5,\"availableFrom\":\"soon\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bedrooms").value("bedrooms must be a whole number"))
                .andExpect(jsonPath("$.errors.monthlyRent").value("monthlyRent must be a whole number"))
                .andExpect(jsonPath("$.errors.availableFrom").value("availableFrom must be a date like 2027-01-01"));
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void patchRejectsFieldsTheServerOwns() throws Exception {
        mvc.perform(patch("/listings/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":5,\"createdAt\":\"2020-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("id can't be changed (use address, monthlyRent, bedrooms or availableFrom)"))
                .andExpect(jsonPath("$.errors.createdAt").exists());
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void patchReturns404WhenMissing() throws Exception {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        mvc.perform(patch("/listings/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monthlyRent\":900}"))
                .andExpect(status().isNotFound());
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void getFiltersByMinBedrooms() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class)))
                .thenReturn(List.of(listing("200 Rideau St", 1400, 2)));

        mvc.perform(get("/listings").param("minBedrooms", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bedrooms").value(2));
    }

    @Test
    void getCombinesMaxRentAndMinBedrooms() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class)))
                .thenReturn(List.of(listing("200 Rideau St", 1400, 2)));

        mvc.perform(get("/listings").param("maxRent", "1500").param("minBedrooms", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].address").value("200 Rideau St"));
        verify(repository, never()).findAll();
    }

    @Test
    void getRejectsNegativeFilters() throws Exception {
        mvc.perform(get("/listings").param("maxRent", "-1").param("minBedrooms", "-2"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.maxRent").value("maxRent cannot be negative"))
                .andExpect(jsonPath("$.errors.minBedrooms").value("minBedrooms cannot be negative"));
    }

    @Test
    void getWithRentRangeUsesFilteredQuery() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class)))
                .thenReturn(List.of(listing("200 Rideau St", 1400, 2)));

        mvc.perform(get("/listings").param("minRent", "1200").param("maxRent", "1500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].address").value("200 Rideau St"));
        verify(repository, never()).findAll();
    }

    @Test
    void getAllowsMinRentEqualToMaxRent() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class))).thenReturn(List.of());

        mvc.perform(get("/listings").param("minRent", "1000").param("maxRent", "1000"))
                .andExpect(status().isOk());
    }

    @Test
    void getRejectsMinRentAboveMaxRent() throws Exception {
        mvc.perform(get("/listings").param("minRent", "2000").param("maxRent", "1000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.minRent").value("minRent cannot be more than maxRent"));
        verify(repository, never()).findAll(anySpec(), any(Sort.class));
    }

    @Test
    void getRejectsNegativeMinRent() throws Exception {
        mvc.perform(get("/listings").param("minRent", "-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.minRent").value("minRent cannot be negative"));
    }

    @Test
    void sortRentAsksRepositoryForCheapestFirst() throws Exception {
        when(repository.findAll(anySpec(), eq(Sort.by("monthlyRent").and(Sort.by("id"))))).thenReturn(List.of(
                listing("75 Laurier Ave E", 950, 1),
                listing("200 Rideau St", 1400, 2)));

        mvc.perform(get("/listings").param("sort", "rent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].monthlyRent").value(950))
                .andExpect(jsonPath("$[1].monthlyRent").value(1400));
    }

    @Test
    void sortMinusRentAsksForMostExpensiveFirstAndKeepsFilters() throws Exception {
        Sort priciestFirst = Sort.by("monthlyRent").descending().and(Sort.by("id"));
        when(repository.findAll(anySpec(), eq(priciestFirst))).thenReturn(List.of(
                listing("200 Rideau St", 1400, 2),
                listing("75 Laurier Ave E", 950, 1)));

        mvc.perform(get("/listings").param("maxRent", "1500").param("sort", "-rent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].monthlyRent").value(1400))
                .andExpect(jsonPath("$[1].monthlyRent").value(950));
    }

    @Test
    void unknownSortIsRejected() throws Exception {
        mvc.perform(get("/listings").param("sort", "address"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sort").value("sort must be rent, -rent or newest"));
    }

    @Test
    void searchReturnsMatchingListings() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class)))
                .thenReturn(List.of(listing("75 Laurier Ave E", 950, 1)));

        mvc.perform(get("/listings").param("q", "laurier").param("maxRent", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].address").value("75 Laurier Ave E"));
    }

    @Test
    void overlongSearchIsRejected() throws Exception {
        mvc.perform(get("/listings").param("q", "x".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.q").value("q must be at most 100 characters"));
    }

    @Test
    void malformedJsonGetsTheUsualErrorShape() throws Exception {
        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON).content("{\"address\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.body").value("request body must be valid JSON with address, monthlyRent and bedrooms"));
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void wrongTypeInBodyGetsTheUsualErrorShape() throws Exception {
        mvc.perform(put("/listings/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"75 Laurier Ave E\",\"monthlyRent\":\"cheap\",\"bedrooms\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.body").exists());
        verify(repository, never()).save(any(Listing.class));
    }

    @Test
    void nonNumericFilterIsRejectedWithFieldMessage() throws Exception {
        mvc.perform(get("/listings").param("maxRent", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.maxRent").value("maxRent must be a whole number"));
    }

    @Test
    void nonNumericIdIsRejectedWithFieldMessage() throws Exception {
        mvc.perform(get("/listings/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("id must be a whole number"));
    }

    @Test
    void postIgnoresAnIdInTheBodySoItCannotOverwriteAListing() throws Exception {
        List<Long> idsPassedToSave = new ArrayList<>();
        when(repository.save(any(Listing.class))).thenAnswer(inv -> {
            Listing saved = inv.getArgument(0);
            idsPassedToSave.add(saved.getId());
            saved.setId(8L);
            return saved;
        });

        mvc.perform(post("/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":1,\"address\":\"200 Rideau St\",\"monthlyRent\":1400,\"bedrooms\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(8));
        assertThat(idsPassedToSave).containsExactly((Long) null);
    }

    @Test
    void withoutPagingEveryListingComesBackWithTheTotal() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class))).thenReturn(List.of(
                listing("75 Laurier Ave E", 950, 1),
                listing("200 Rideau St", 1400, 2)));

        mvc.perform(get("/listings"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "2"))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void pageAndSizeReturnOnePageAndTheOverallTotal() throws Exception {
        Sort cheapestFirst = Sort.by("monthlyRent").and(Sort.by("id"));
        PageRequest secondPage = PageRequest.of(1, 2, cheapestFirst);
        when(repository.findAll(anySpec(), eq((Pageable) secondPage))).thenReturn(new PageImpl<>(
                List.of(listing("340 Gloucester St", 1000, 3), listing("200 Rideau St", 1400, 2)),
                secondPage, 5));

        mvc.perform(get("/listings").param("page", "1").param("size", "2").param("sort", "rent"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "5"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].address").value("340 Gloucester St"));
    }

    @Test
    void sizeAloneStartsAtTheFirstPageAndPageAloneUsesTwenty() throws Exception {
        when(repository.findAll(anySpec(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        mvc.perform(get("/listings").param("size", "5")).andExpect(status().isOk());
        verify(repository).findAll(anySpec(), eq((Pageable) PageRequest.of(0, 5, Sort.by("id"))));

        mvc.perform(get("/listings").param("page", "2")).andExpect(status().isOk());
        verify(repository).findAll(anySpec(), eq((Pageable) PageRequest.of(2, 20, Sort.by("id"))));
    }

    @Test
    void badPagingValuesAreRejected() throws Exception {
        mvc.perform(get("/listings").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.page").value("page cannot be negative"));
        mvc.perform(get("/listings").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").value("size must be between 1 and 100"));
        mvc.perform(get("/listings").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").value("size must be between 1 and 100"));
    }

    @Test
    void clientsCannotSetTheTimestampsButSeeThemInResponses() throws Exception {
        List<Listing> passedToSave = new ArrayList<>();
        when(repository.save(any(Listing.class))).thenAnswer(inv -> {
            Listing l = inv.getArgument(0);
            passedToSave.add(l);
            Listing saved = listing(l.getAddress(), l.getMonthlyRent(), l.getBedrooms());
            saved.setId(9L);
            saved.setCreatedAt(Instant.parse("2026-11-27T15:00:00Z"));
            saved.setUpdatedAt(Instant.parse("2026-11-27T15:00:00Z"));
            return saved;
        });

        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"address\":\"1 Nicholas St\",\"monthlyRent\":800,\"bedrooms\":1,"
                        + "\"createdAt\":\"2001-01-01T00:00:00Z\",\"updatedAt\":\"2001-01-01T00:00:00Z\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").value("2026-11-27T15:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-11-27T15:00:00Z"));

        assertThat(passedToSave.get(0).getCreatedAt()).isNull();
        assertThat(passedToSave.get(0).getUpdatedAt()).isNull();
    }

    @Test
    void sortNewestAsksForTheMostRecentlyAddedFirst() throws Exception {
        Sort newestFirst = Sort.by(Sort.Order.desc("createdAt").nullsLast(), Sort.Order.desc("id"));
        when(repository.findAll(anySpec(), eq(newestFirst))).thenReturn(List.of(listing("1 Nicholas St", 800, 1)));

        mvc.perform(get("/listings").param("sort", "newest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].address").value("1 Nicholas St"));
    }

    @Test
    void availableFromIsSavedAndReturnedAsAnIsoDate() throws Exception {
        when(repository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/listings").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"address\":\"1 Nicholas St\",\"monthlyRent\":800,\"bedrooms\":1,\"availableFrom\":\"2027-01-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableFrom").value("2027-01-01"));
    }

    @Test
    void putUpdatesAvailableFrom() throws Exception {
        Listing existing = listing("1 Nicholas St", 800, 1);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/listings/1").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"address\":\"1 Nicholas St\",\"monthlyRent\":800,\"bedrooms\":1,\"availableFrom\":\"2027-05-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableFrom").value("2027-05-01"));
    }

    @Test
    void availableByAcceptsAnIsoDate() throws Exception {
        when(repository.findAll(anySpec(), any(Sort.class))).thenReturn(List.of(listing("10 Daly Ave", 900, 1)));

        mvc.perform(get("/listings").param("availableBy", "2027-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].address").value("10 Daly Ave"));
    }

    @Test
    void availableByThatIsNotADateIsRejected() throws Exception {
        mvc.perform(get("/listings").param("availableBy", "soon"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.availableBy").value("availableBy must be a date like 2027-01-01"));
    }

    @Test
    void statsSummarizeTheMatchingRents() throws Exception {
        when(repository.findAll(anySpec())).thenReturn(List.of(
                listing("75 Laurier Ave E", 950, 1),
                listing("200 Rideau St", 1400, 2),
                listing("10 Daly Ave", 900, 1)));

        mvc.perform(get("/listings/stats").param("maxRent", "1500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.minRent").value(900))
                .andExpect(jsonPath("$.maxRent").value(1400))
                .andExpect(jsonPath("$.averageRent").value(1083.33));
    }

    @Test
    void statsWithNoMatchesHaveACountOfZeroAndNoRents() throws Exception {
        when(repository.findAll(anySpec())).thenReturn(List.of());

        mvc.perform(get("/listings/stats").param("q", "nowhere"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.minRent").doesNotExist())
                .andExpect(jsonPath("$.averageRent").doesNotExist());
    }

    @Test
    void statsRejectMinRentAboveMaxRentLikeTheList() throws Exception {
        mvc.perform(get("/listings/stats").param("minRent", "1500").param("maxRent", "1000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.minRent").value("minRent cannot be more than maxRent"));

        verify(repository, never()).findAll(anySpec());
    }

    @Test
    void statsRejectANegativeFilter() throws Exception {
        mvc.perform(get("/listings/stats").param("minBedrooms", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.minBedrooms").value("minBedrooms cannot be negative"));
    }

    // "stats" must not be read as a listing id (that would be a 400 for a non-number id).
    @Test
    void statsPathIsNotMistakenForAnId() throws Exception {
        when(repository.findAll(anySpec())).thenReturn(List.of());

        mvc.perform(get("/listings/stats")).andExpect(status().isOk());
        verify(repository, never()).findById(any());
    }
}
