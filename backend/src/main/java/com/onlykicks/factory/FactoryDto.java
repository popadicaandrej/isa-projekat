package com.onlykicks.factory;

public record FactoryDto(long id, String name, String address, String city, String country, long version) {

    static FactoryDto from(Factory f) {
        return new FactoryDto(f.getId(), f.getName(), f.getAddress(), f.getCity(), f.getCountry(), f.getVersion());
    }
}
