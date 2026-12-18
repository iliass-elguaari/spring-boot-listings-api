package com.example.listings;

import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;




@Entity
public class Listing {
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Id 
    private Long id;
    @NotBlank(message = "address is required")
    @Size(max = 200, message = "address must be at most 200 characters")
    private String address;

    // Integer instead of int so a body that leaves them out gets a 400. With int,
    // {"address": "..."} alone used to save a listing with rent 0 and 0 bedrooms.
    @NotNull(message = "monthlyRent is required")
    @Min(value = 0, message = "monthlyRent cannot be negative")
    private Integer monthlyRent;

    @NotNull(message = "bedrooms is required")
    @Min(value = 0, message = "bedrooms cannot be negative")
    private Integer bedrooms;

    // First day a tenant can move in. Null means available now.
    private LocalDate availableFrom;

    // Set by Hibernate when the row is inserted and on every update.
    // READ_ONLY means clients see them in responses but can't send their own.
    @CreationTimestamp
    @Column(updatable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant createdAt;

    @UpdateTimestamp
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant updatedAt;
    
    public Long getId() {
        return id;
    }
    public void setId(Long id) {
        this.id = id;
    }
    public String getAddress() {
        return address;
    }
    public void setAddress(String address) {
        this.address = address;
    }
    public Integer getMonthlyRent() {
        return monthlyRent;
    }
    public void setMonthlyRent(Integer monthlyRent) {
        this.monthlyRent = monthlyRent;
    }
    public Integer getBedrooms() {
        return bedrooms;
    }
    public void setBedrooms(Integer bedrooms) {
        this.bedrooms = bedrooms;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
    public Instant getUpdatedAt() {
        return updatedAt;
    }
    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
    public LocalDate getAvailableFrom() {
        return availableFrom;
    }
    public void setAvailableFrom(LocalDate availableFrom) {
        this.availableFrom = availableFrom;
    }

}
