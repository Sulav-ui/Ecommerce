package com.ecommerce.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Customer;
import com.ecommerce.enums.Role;



import jakarta.persistence.LockModeType;


@Repository
public interface CustomerRepository
        extends JpaRepository<Customer, Long> {


    // ==========================================
    // 1. EXISTING AUTHENTICATION METHODS
    // ==========================================

    Optional<Customer> findByEmail(String email);


    boolean existsByEmail(String email);


    // ==========================================
    // 2. LOCK CUSTOMER BY EMAIL
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Customer c
        WHERE c.email = :email
        """)
    Optional<Customer> findByEmailForUpdate(

            @Param("email")
            String email
    );


    // ==========================================
    // 3. FIND ACTIVE USERS BY ROLE
    // ==========================================

    List<Customer> findByRoleAndActiveTrue(
            Role role
    );


    // ==========================================
    // 4. FIND CUSTOMER BY ID AND ROLE
    // ==========================================

    Optional<Customer> findByIdAndRole(

            Long id,

            Role role
    );


    // ==========================================
    // 5. LOCK CUSTOMER BY ID AND ROLE
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Customer c
        WHERE c.id = :customerId
            AND c.role = :role
        """)
    Optional<Customer> findByIdAndRoleForUpdate(

            @Param("customerId")
            Long customerId,

            @Param("role")
            Role role
    );


    // ==========================================
    // 6. FIND ALL CUSTOMERS BY ROLE
    // ==========================================

    Page<Customer> findByRole(

            Role role,

            Pageable pageable
    );


    // ==========================================
    // 7. FILTER CUSTOMERS BY ACCOUNT STATUS
    // ==========================================

    Page<Customer> findByRoleAndActive(

            Role role,

            boolean active,

            Pageable pageable
    );


    // ==========================================
    // 8. ADMIN CUSTOMER SEARCH
    // ==========================================

    @Query(
        value = """
            SELECT c
            FROM Customer c
            WHERE c.role = :role

                AND (
                    :active IS NULL
                    OR c.active = :active
                )

                AND (
                    :keyword IS NULL

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(c.firstName)
                    ) > 0

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(c.lastName)
                    ) > 0

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(
                            CONCAT(
                                CONCAT(c.firstName, ' '),
                                c.lastName
                            )
                        )
                    ) > 0

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(c.email)
                    ) > 0

                    OR LOCATE(
                        :keyword,
                        c.phone
                    ) > 0
                )
            """,

        countQuery = """
            SELECT COUNT(c.id)
            FROM Customer c
            WHERE c.role = :role

                AND (
                    :active IS NULL
                    OR c.active = :active
                )

                AND (
                    :keyword IS NULL

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(c.firstName)
                    ) > 0

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(c.lastName)
                    ) > 0

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(
                            CONCAT(
                                CONCAT(c.firstName, ' '),
                                c.lastName
                            )
                        )
                    ) > 0

                    OR LOCATE(
                        LOWER(:keyword),
                        LOWER(c.email)
                    ) > 0

                    OR LOCATE(
                        :keyword,
                        c.phone
                    ) > 0
                )
            """
    )
    Page<Customer> searchCustomers(

            @Param("role")
            Role role,

            @Param("keyword")
            String keyword,

            @Param("active")
            Boolean active,

            Pageable pageable
    );


    // ==========================================
    // 9. COUNT CUSTOMERS BY ROLE
    // ==========================================

    long countByRole(Role role);


    // ==========================================
    // 10. COUNT ACTIVE CUSTOMERS
    // ==========================================

    long countByRoleAndActiveTrue(Role role);


    // ==========================================
    // 11. COUNT INACTIVE CUSTOMERS
    // ==========================================

    long countByRoleAndActiveFalse(Role role);


    // ==========================================
    // 12. COUNT NEW CUSTOMERS BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)
        FROM Customer c
        WHERE c.role = :role
            AND c.createdAt >= :startDate
            AND c.createdAt < :endDate
        """)
    long countNewCustomers(

            @Param("role")
            Role role,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 13. FIND NEW CUSTOMERS BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT c
        FROM Customer c
        WHERE c.role = :role
            AND c.createdAt >= :startDate
            AND c.createdAt < :endDate
        """)
    Page<Customer> findNewCustomers(

            @Param("role")
            Role role,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            Pageable pageable
    );


    // ==========================================
    // 14. COUNT CUSTOMERS WITH ORDERS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)
        FROM Customer c
        WHERE c.role = :role
            AND EXISTS (
                SELECT o.id
                FROM Order o
                WHERE o.customer.id = c.id
                    AND o.placedAt IS NOT NULL
            )
        """)
    long countCustomersWithOrders(

            @Param("role")
            Role role
    );


    // ==========================================
    // 15. COUNT CUSTOMERS WITHOUT ORDERS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)
        FROM Customer c
        WHERE c.role = :role
            AND NOT EXISTS (
                SELECT o.id
                FROM Order o
                WHERE o.customer.id = c.id
                    AND o.placedAt IS NOT NULL
            )
        """)
    long countCustomersWithoutOrders(

            @Param("role")
            Role role
    );


    // ==========================================
    // 16. CHECK CUSTOMER EXISTS BY ID AND ROLE
    // ==========================================

    boolean existsByIdAndRole(

            Long id,

            Role role
    );

}