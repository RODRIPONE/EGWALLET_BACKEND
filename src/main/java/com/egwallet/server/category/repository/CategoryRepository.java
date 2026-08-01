package com.egwallet.server.category.repository;

import com.egwallet.server.category.entity.Category;
import com.egwallet.server.common.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("""
        SELECT c FROM Category c
        WHERE (c.user IS NULL OR c.user.id = :userId)
          AND (:type IS NULL OR c.type = :type)
        ORDER BY c.isDefault DESC, c.name ASC
        """)
    List<Category> findAllForUser(@Param("userId") Long userId,
                                   @Param("type") TransactionType type);

    @Query("SELECT c FROM Category c WHERE c.id = :id AND (c.user IS NULL OR c.user.id = :userId)")
    Optional<Category> findByIdAndUserIdOrGlobal(@Param("id") Long id, @Param("userId") Long userId);

    boolean existsByNameAndTypeAndUserId(String name, TransactionType type, Long userId);

    // Catégorie "Autre" par défaut pour rattacher les transactions orphelines
    @Query("SELECT c FROM Category c WHERE c.user IS NULL AND c.isDefault = true AND c.type = :type AND c.name LIKE '%Autre%'")
    Optional<Category> findDefaultOtherCategory(@Param("type") TransactionType type);
}
