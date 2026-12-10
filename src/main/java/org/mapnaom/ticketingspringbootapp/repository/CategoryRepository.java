package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
