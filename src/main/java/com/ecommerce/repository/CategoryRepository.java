package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Category;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface CategoryRepository
        extends JpaRepository<Category, Long> {

    // Check for duplicate category names
    boolean existsByNameIgnoreCase(String name);

    // Check for duplicate names during update
    boolean existsByNameIgnoreCaseAndIdNot(
            String name, Long id);

    // Find all non-deleted categories
    List<Category> findByDeletedFalse();

    // Find a specific non-deleted category
    Optional<Category> findByIdAndDeletedFalse(Long id);

    // Find all active and non-deleted categories
    List<Category> findByActiveTrueAndDeletedFalse();

    // Find a specific active and non-deleted category
    Optional<Category> findByIdAndActiveTrueAndDeletedFalse(
            Long id);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Category c WHERE c.id = :id AND c.deleted = false")
    Optional<Category> findByIdAndDeletedFalseForUpdate(
            @Param("id") Long id);
}