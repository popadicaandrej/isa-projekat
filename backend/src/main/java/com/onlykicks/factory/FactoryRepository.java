package com.onlykicks.factory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FactoryRepository extends JpaRepository<Factory, Long> {

    // Jedan atomski DELETE; broj obrisanih redova kaze da li je fabrika postojala
    @Modifying
    @Query("delete from Factory f where f.id = :id")
    int deleteByIdReturningCount(long id);
}
