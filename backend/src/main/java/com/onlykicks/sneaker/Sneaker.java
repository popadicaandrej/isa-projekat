package com.onlykicks.sneaker;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "sneakers")
public class Sneaker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "total_stock", nullable = false)
    private int totalStock;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Izmena velicina ili slika takodje povecava verziju, jer su deo patike
    @Version
    private long version;

    @ElementCollection
    @CollectionTable(name = "sneaker_sizes", joinColumns = @JoinColumn(name = "sneaker_id"))
    private Set<SizeStock> sizes = new HashSet<>();

    // Redosled slika se cuva u koloni position; prva slika je naslovna
    @ElementCollection
    @CollectionTable(name = "sneaker_images", joinColumns = @JoinColumn(name = "sneaker_id"))
    @OrderColumn(name = "position")
    @Column(name = "image_key", nullable = false)
    private List<String> imageKeys = new ArrayList<>();

    public void replaceSizes(List<SizeStock> newSizes) {
        sizes.clear();
        sizes.addAll(newSizes);
        totalStock = newSizes.stream().mapToInt(SizeStock::getQuantity).sum();
    }

    public void replaceImageKeys(List<String> keys) {
        imageKeys.clear();
        imageKeys.addAll(keys);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getBrandId() {
        return brandId;
    }

    public void setBrandId(Long brandId) {
        this.brandId = brandId;
    }

    public int getTotalStock() {
        return totalStock;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public long getVersion() {
        return version;
    }

    public Set<SizeStock> getSizes() {
        return sizes;
    }

    public List<String> getImageKeys() {
        return imageKeys;
    }
}
