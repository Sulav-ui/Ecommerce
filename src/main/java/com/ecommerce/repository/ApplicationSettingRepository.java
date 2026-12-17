package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.ApplicationSetting;
import com.ecommerce.enums.SettingCategory;
import com.ecommerce.enums.SettingDataType;
import com.ecommerce.enums.SettingKey;

import jakarta.persistence.LockModeType;

@Repository
public interface ApplicationSettingRepository
        extends JpaRepository<ApplicationSetting, Long> {

    // ==========================================
    // 1. FIND SETTING BY KEY
    // ==========================================

    Optional<ApplicationSetting> findBySettingKey(
            SettingKey settingKey
    );


    // ==========================================
    // 2. CHECK SETTING EXISTENCE
    // ==========================================

    boolean existsBySettingKey(
            SettingKey settingKey
    );


    // ==========================================
    // 3. FIND ALL SETTINGS
    // ==========================================

    List<ApplicationSetting>
            findAllByOrderByCategoryAscSettingKeyAsc();


    // ==========================================
    // 4. FIND SETTINGS BY CATEGORY
    // ==========================================

    List<ApplicationSetting>
            findByCategoryOrderBySettingKeyAsc(
                    SettingCategory category
            );


    // ==========================================
    // 5. FIND SETTINGS BY DATA TYPE
    // ==========================================

    List<ApplicationSetting>
            findByDataTypeOrderBySettingKeyAsc(
                    SettingDataType dataType
            );


    // ==========================================
    // 6. FIND EDITABLE SETTINGS
    // ==========================================

    List<ApplicationSetting>
            findByEditableTrueOrderByCategoryAscSettingKeyAsc();


    // ==========================================
    // 7. FIND PROTECTED SETTINGS
    // ==========================================

    List<ApplicationSetting>
            findByEditableFalseOrderByCategoryAscSettingKeyAsc();


    // ==========================================
    // 8. FIND PUBLIC SETTINGS
    // ==========================================

    List<ApplicationSetting>
            findByPublicVisibleTrueOrderByCategoryAscSettingKeyAsc();


    // ==========================================
    // 9. FIND EDITABLE SETTINGS BY CATEGORY
    // ==========================================

    List<ApplicationSetting>
            findByCategoryAndEditableTrueOrderBySettingKeyAsc(
                    SettingCategory category
            );


    // ==========================================
    // 10. FIND MULTIPLE SETTINGS BY KEYS
    // ==========================================

    List<ApplicationSetting> findBySettingKeyIn(
            List<SettingKey> settingKeys
    );


    // ==========================================
    // 11. COUNT SETTINGS BY CATEGORY
    // ==========================================

    long countByCategory(
            SettingCategory category
    );


    // ==========================================
    // 12. COUNT EDITABLE SETTINGS
    // ==========================================

    long countByEditableTrue();


    // ==========================================
    // 13. COUNT PUBLIC SETTINGS
    // ==========================================

    long countByPublicVisibleTrue();


    // ==========================================
    // 14. FIND MODIFIED SETTINGS
    // ==========================================

    @Query("""
            SELECT s
            FROM ApplicationSetting s
            WHERE s.settingValue <> s.defaultValue
            ORDER BY s.category, s.settingKey
            """)
    List<ApplicationSetting> findModifiedSettings();


    // ==========================================
    // 15. FIND SETTING WITH WRITE LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM ApplicationSetting s
            WHERE s.settingKey = :settingKey
            """)
    Optional<ApplicationSetting> findBySettingKeyForUpdate(
            @Param("settingKey") SettingKey settingKey
    );


    // ==========================================
    // 16. FIND MULTIPLE SETTINGS WITH WRITE LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM ApplicationSetting s
            WHERE s.settingKey IN :settingKeys
            ORDER BY s.settingKey
            """)
    List<ApplicationSetting> findBySettingKeysForUpdate(
            @Param("settingKeys") List<SettingKey> settingKeys
    );


    // ==========================================
    // 17. FIND CATEGORY SETTINGS WITH WRITE LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM ApplicationSetting s
            WHERE s.category = :category
            ORDER BY s.settingKey
            """)
    List<ApplicationSetting> findByCategoryForUpdate(
            @Param("category") SettingCategory category
    );


    // ==========================================
    // 18. FIND ALL SETTINGS WITH WRITE LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM ApplicationSetting s
            ORDER BY s.settingKey
            """)
    List<ApplicationSetting> findAllForUpdate();
}