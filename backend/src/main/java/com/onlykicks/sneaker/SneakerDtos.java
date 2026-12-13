package com.onlykicks.sneaker;

import java.util.List;

public final class SneakerDtos {

    private SneakerDtos() {
    }

    public record SneakerCard(long id, String name, String brand, String coverImageUrl, List<Integer> sizes,
                              boolean lowStock) {
    }

    public record BrandRef(long id, String name) {
    }

    public record ImageDto(String key, String url) {
    }

    public record SizeDto(int size, int quantity) {
    }

    public record SneakerDetail(long id, String name, String reference, BrandRef brand, List<ImageDto> images,
                                List<SizeDto> sizes, long version) {
    }

    public record SneakerRequest(String name, Long brandId, List<SizeDto> sizes, List<String> imageKeys, Long version) {
    }

    public record CreatedResponse(long id) {
    }
}
