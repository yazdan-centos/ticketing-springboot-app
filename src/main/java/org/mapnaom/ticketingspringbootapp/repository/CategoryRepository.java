package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    @Query("select c.id from Category c where c.name = :name")
    Optional<Long> idByName(String name);
}
