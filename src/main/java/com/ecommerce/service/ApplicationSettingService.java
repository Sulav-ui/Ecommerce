package com.ecommerce.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.ApplicationSettingResponse;
import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.BulkUpdateSettingsRequest;
import com.ecommerce.dto.PublicConfigurationResponse;
import com.ecommerce.dto.SettingCategoryResponse;
import com.ecommerce.dto.UpdateApplicationSettingRequest;
import com.ecommerce.entity.ApplicationSetting;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.SettingCategory;
import com.ecommerce.enums.SettingKey;
import com.ecommerce.exception.InvalidSettingValueException;
import com.ecommerce.exception.SettingNotFoundException;
import com.ecommerce.repository.ApplicationSettingRepository;
import com.ecommerce.util.ApplicationSettingValidator;
import com.ecommerce.util.SettingDependencyValidator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApplicationSettingService {

    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final ApplicationSettingRepository
            applicationSettingRepository;

    private final ApplicationSettingValidator
            settingValidator;

    private final SettingDependencyValidator
            dependencyValidator;

    private final PaymentConfigurationService
            paymentConfigurationService;


    // ==========================================
    // 2. VALIDATE SETTING KEY
    // ==========================================

    private void validateSettingKey(SettingKey key) {

        if (key == null) {
            throw new InvalidSettingValueException(
                    "Setting key is required"
            );
        }
    }


    // ==========================================
    // 3. VALIDATE CATEGORY
    // ==========================================

    private void validateCategory(SettingCategory category) {

        if (category == null) {
            throw new InvalidSettingValueException(
                    "Setting category is required"
            );
        }
    }


    // ==========================================
    // 4. VALIDATE ADMINISTRATOR
    // ==========================================

    private void validateAdministrator(String updatedBy) {

        if (updatedBy == null
                || updatedBy.isBlank()
                || updatedBy.length() > 255) {

            throw new InvalidSettingValueException(
                    "Valid administrator identity is required"
            );
        }
    }


    // ==========================================
    // 5. FIND SETTING OR THROW
    // ==========================================

    private ApplicationSetting findSettingOrThrow(
            SettingKey key
    ) {

        validateSettingKey(key);

        return applicationSettingRepository
                .findBySettingKey(key)
                .orElseThrow(
                        () -> new SettingNotFoundException(key)
                );
    }


    // ==========================================
    // 6. VALIDATE SETTING VERSION
    // ==========================================

    private void validateVersion(
            ApplicationSetting setting,
            Long requestedVersion
    ) {

        if (requestedVersion == null
                || requestedVersion < 0) {

            throw new InvalidSettingValueException(
                    setting.getSettingKey(),
                    "A valid configuration version is required"
            );
        }

        if (!Objects.equals(
                setting.getVersion(),
                requestedVersion
        )) {

            throw new OptimisticLockingFailureException(
                    "Configuration has been modified: "
                            + setting.getSettingKey()
                            + ". Refresh and try again."
            );
        }
    }


    // ==========================================
    // 7. MAP ENTITY TO RESPONSE
    // ==========================================

    private ApplicationSettingResponse mapToResponse(
            ApplicationSetting setting
    ) {

        SettingKey key = setting.getSettingKey();

        ApplicationSettingResponse response =
                new ApplicationSettingResponse();

        response.setId(setting.getId());
        response.setSettingKey(key);
        response.setSettingValue(setting.getSettingValue());
        response.setDefaultValue(key.getDefaultValue());
        response.setCategory(key.getCategory());
        response.setDataType(key.getDataType());
        response.setDescription(key.getDescription());
        response.setEditable(key.isEditable());
        response.setPublicVisible(key.isPublicVisible());

        response.setModified(
                !Objects.equals(
                        setting.getSettingValue(),
                        key.getDefaultValue()
                )
        );

        response.setUpdatedBy(setting.getUpdatedBy());
        response.setCreatedAt(setting.getCreatedAt());
        response.setUpdatedAt(setting.getUpdatedAt());
        response.setVersion(setting.getVersion());

        return response;
    }


    // ==========================================
    // 8. MAP MULTIPLE SETTINGS
    // ==========================================

    private List<ApplicationSettingResponse> mapToResponses(
            List<ApplicationSetting> settings
    ) {

        return settings.stream()
                .map(this::mapToResponse)
                .toList();
    }


    // ==========================================
    // 9. BUILD ENTITY MAP
    // ==========================================

    private Map<SettingKey, ApplicationSetting> buildEntityMap(
            List<ApplicationSetting> settings
    ) {

        Map<SettingKey, ApplicationSetting> result =
                new EnumMap<>(SettingKey.class);

        for (ApplicationSetting setting : settings) {

            ApplicationSetting previous = result.put(
                    setting.getSettingKey(),
                    setting
            );

            if (previous != null) {

                throw new IllegalStateException(
                        "Duplicate application setting: "
                                + setting.getSettingKey()
                );
            }
        }

        for (SettingKey key : SettingKey.values()) {

            if (!result.containsKey(key)) {

                throw new IllegalStateException(
                        "Required application setting is missing: "
                                + key
                );
            }
        }

        return result;
    }


    // ==========================================
    // 10. BUILD CONFIGURATION VALUE MAP
    // ==========================================

    private Map<SettingKey, String> buildValueMap(
            List<ApplicationSetting> settings
    ) {

        Map<SettingKey, ApplicationSetting> entityMap =
                buildEntityMap(settings);

        Map<SettingKey, String> values =
                new EnumMap<>(SettingKey.class);

        for (SettingKey key : SettingKey.values()) {

            values.put(
                    key,
                    entityMap.get(key).getSettingValue()
            );
        }

        return values;
    }


    // ==========================================
    // 11. VALIDATE STORED CONFIGURATION
    // ==========================================

    private void validateStoredConfiguration(
            Map<SettingKey, String> values
    ) {

        try {

            dependencyValidator.validateDependencies(values);

        } catch (InvalidSettingValueException exception) {

            throw new IllegalStateException(
                    "Stored application configuration is invalid",
                    exception
            );
        }
    }


    // ==========================================
    // 12. GET INTERNAL CONFIGURATION VALUE
    // ==========================================

    private String getInternalValue(SettingKey key) {

        validateSettingKey(key);

        ApplicationSetting setting =
                applicationSettingRepository
                        .findBySettingKey(key)
                        .orElseThrow(
                                () -> new IllegalStateException(
                                        "Required application setting "
                                                + "is missing: "
                                                + key
                                )
                        );

        try {

            return settingValidator.validateAndNormalize(
                    key,
                    setting.getSettingValue()
            );

        } catch (InvalidSettingValueException exception) {

            throw new IllegalStateException(
                    "Invalid stored application setting: " + key,
                    exception
            );
        }
    }


    // ==========================================
    // 13. GET STRING CONFIGURATION
    // ==========================================

    public String getString(SettingKey key) {

        return settingValidator.toStringValue(
                key,
                getInternalValue(key)
        );
    }


    // ==========================================
    // 14. GET INTEGER CONFIGURATION
    // ==========================================

    public Integer getInteger(SettingKey key) {

        return settingValidator.toInteger(
                key,
                getInternalValue(key)
        );
    }


    // ==========================================
    // 15. GET DECIMAL CONFIGURATION
    // ==========================================

    public BigDecimal getDecimal(SettingKey key) {

        return settingValidator.toDecimal(
                key,
                getInternalValue(key)
        );
    }


    // ==========================================
    // 16. GET BOOLEAN CONFIGURATION
    // ==========================================

    public Boolean getBoolean(SettingKey key) {

        return settingValidator.toBoolean(
                key,
                getInternalValue(key)
        );
    }


    // ==========================================
    // 17. GET CONFIGURATION SNAPSHOT
    // ==========================================

    public ApplicationSettingSnapshot getSnapshot() {

        List<ApplicationSetting> settings =
                applicationSettingRepository
                        .findAllByOrderByCategoryAscSettingKeyAsc();

        Map<SettingKey, String> values =
                buildValueMap(settings);

        validateStoredConfiguration(values);

        return new ApplicationSettingSnapshot(
                values,
                settingValidator
        );
    }


    // ==========================================
    // 18. GET ALL SETTINGS - ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public List<ApplicationSettingResponse> getAllSettings() {

        return mapToResponses(
                applicationSettingRepository
                        .findAllByOrderByCategoryAscSettingKeyAsc()
        );
    }


    // ==========================================
    // 19. GET INDIVIDUAL SETTING - ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public ApplicationSettingResponse getSetting(
            SettingKey key
    ) {

        return mapToResponse(findSettingOrThrow(key));
    }


    // ==========================================
    // 20. GET SETTINGS BY CATEGORY
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public List<ApplicationSettingResponse> getSettingsByCategory(
            SettingCategory category
    ) {

        validateCategory(category);

        return applicationSettingRepository
                .findAllByOrderByCategoryAscSettingKeyAsc()
                .stream()
                .filter(setting ->
                        setting.getSettingKey().getCategory()
                                == category
                )
                .map(this::mapToResponse)
                .toList();
    }


    // ==========================================
    // 21. GET EDITABLE SETTINGS
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public List<ApplicationSettingResponse> getEditableSettings() {

        return applicationSettingRepository
                .findAllByOrderByCategoryAscSettingKeyAsc()
                .stream()
                .filter(setting ->
                        setting.getSettingKey().isEditable()
                )
                .map(this::mapToResponse)
                .toList();
    }


    // ==========================================
    // 22. GET MODIFIED SETTINGS
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public List<ApplicationSettingResponse> getModifiedSettings() {

        return applicationSettingRepository
                .findAllByOrderByCategoryAscSettingKeyAsc()
                .stream()
                .map(this::mapToResponse)
                .filter(ApplicationSettingResponse::isModified)
                .toList();
    }


    // ==========================================
    // 23. GET CATEGORY DESCRIPTION
    // ==========================================

    private String getCategoryDescription(
            SettingCategory category
    ) {

        return switch (category) {

            case GENERAL ->
                    "General store configuration";

            case SHIPPING ->
                    "Shipping charges and free shipping rules";

            case TAX ->
                    "Tax calculation configuration";

            case PAYMENT ->
                    "Payment methods and order amount limits";

            case INVENTORY ->
                    "Inventory thresholds and stock reservations";

            case PRODUCT ->
                    "Product pricing, discounts and images";

            case CART ->
                    "Cart limits, coupons and checkout rules";
        };
    }


    // ==========================================
    // 24. BUILD CATEGORY RESPONSE
    // ==========================================

    private SettingCategoryResponse buildCategoryResponse(
            SettingCategory category,
            List<ApplicationSettingResponse> settings
    ) {

        List<ApplicationSettingResponse> categorySettings =
                settings.stream()
                        .filter(setting ->
                                setting.getCategory() == category
                        )
                        .toList();

        long totalSettings = categorySettings.size();

        long editableSettings =
                categorySettings.stream()
                        .filter(ApplicationSettingResponse::isEditable)
                        .count();

        long modifiedSettings =
                categorySettings.stream()
                        .filter(ApplicationSettingResponse::isModified)
                        .count();

        long publicSettings =
                categorySettings.stream()
                        .filter(ApplicationSettingResponse::isPublicVisible)
                        .count();

        SettingCategoryResponse response =
                new SettingCategoryResponse();

        response.setCategory(category);

        response.setDescription(
                getCategoryDescription(category)
        );

        response.setTotalSettings(totalSettings);
        response.setEditableSettings(editableSettings);

        response.setProtectedSettings(
                totalSettings - editableSettings
        );

        response.setModifiedSettings(modifiedSettings);
        response.setPublicSettings(publicSettings);
        response.setSettings(categorySettings);

        return response;
    }


    // ==========================================
    // 25. GET CATEGORY SUMMARY
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public SettingCategoryResponse getCategorySummary(
            SettingCategory category
    ) {

        validateCategory(category);

        List<ApplicationSettingResponse> settings =
                mapToResponses(
                        applicationSettingRepository
                                .findAllByOrderByCategoryAscSettingKeyAsc()
                );

        return buildCategoryResponse(
                category,
                settings
        );
    }


    // ==========================================
    // 26. GET ALL CATEGORY SUMMARIES
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public List<SettingCategoryResponse> getAllCategories() {

        List<ApplicationSettingResponse> settings =
                mapToResponses(
                        applicationSettingRepository
                                .findAllByOrderByCategoryAscSettingKeyAsc()
                );

        List<SettingCategoryResponse> categories =
                new ArrayList<>();

        for (SettingCategory category : SettingCategory.values()) {

            categories.add(
                    buildCategoryResponse(category, settings)
            );
        }

        return categories;
    }


    // ==========================================
    // 27. APPLY SETTING CHANGE
    // ==========================================

    private void applySettingChange(
            ApplicationSetting setting,
            String normalizedValue,
            String updatedBy
    ) {

        if (Objects.equals(
                setting.getSettingValue(),
                normalizedValue
        )) {

            return;
        }

        setting.setSettingValue(normalizedValue);
        setting.setUpdatedBy(updatedBy.strip());
    }


    // ==========================================
    // 28. UPDATE SINGLE SETTING
    // ==========================================

    @Transactional
    @PreAuthorize(
            "hasRole('ADMIN') and #p2 == authentication.name"
    )
    public ApplicationSettingResponse updateSetting(
            SettingKey key,
            UpdateApplicationSettingRequest request,
            String updatedBy
    ) {

        validateSettingKey(key);
        validateAdministrator(updatedBy);

        if (request == null) {

            throw new InvalidSettingValueException(
                    "Configuration update request is required"
            );
        }

        settingValidator.validateEditable(key);

        String normalizedValue =
                settingValidator.validateAndNormalize(
                        key,
                        request.getSettingValue()
                );

        List<ApplicationSetting> lockedSettings =
                applicationSettingRepository.findAllForUpdate();

        Map<SettingKey, ApplicationSetting> entityMap =
                buildEntityMap(lockedSettings);

        ApplicationSetting setting = entityMap.get(key);

        validateVersion(
                setting,
                request.getVersion()
        );

        Map<SettingKey, String> proposedValues =
                buildValueMap(lockedSettings);

        proposedValues.put(key, normalizedValue);

        dependencyValidator.validateDependencies(
                proposedValues
        );

        applySettingChange(
                setting,
                normalizedValue,
                updatedBy
        );

        ApplicationSetting savedSetting =
                applicationSettingRepository.saveAndFlush(setting);

        return mapToResponse(savedSetting);
    }


    // ==========================================
    // 29. VALIDATE BULK UPDATE REQUEST
    // ==========================================

    private void validateBulkUpdateRequest(
            BulkUpdateSettingsRequest request
    ) {

        if (request == null
                || request.getSettings() == null
                || request.getSettings().isEmpty()) {

            throw new InvalidSettingValueException(
                    "At least one configuration update is required"
            );
        }

        if (request.getSettings().size()
                > SettingKey.values().length) {

            throw new InvalidSettingValueException(
                    "Too many configuration updates"
            );
        }

        Set<SettingKey> processedKeys =
                EnumSet.noneOf(SettingKey.class);

        for (BulkUpdateSettingsRequest.SettingUpdate update
                : request.getSettings()) {

            if (update == null) {

                throw new InvalidSettingValueException(
                        "Configuration update cannot be null"
                );
            }

            validateSettingKey(update.getSettingKey());

            if (!processedKeys.add(update.getSettingKey())) {

                throw new InvalidSettingValueException(
                        update.getSettingKey(),
                        "Duplicate setting key in bulk update"
                );
            }

            settingValidator.validateEditable(
                    update.getSettingKey()
            );
        }
    }


    // ==========================================
    // 30. BULK UPDATE SETTINGS
    // ==========================================

    @Transactional
    @PreAuthorize(
            "hasRole('ADMIN') and #p1 == authentication.name"
    )
    public List<ApplicationSettingResponse> bulkUpdateSettings(
            BulkUpdateSettingsRequest request,
            String updatedBy
    ) {

        validateAdministrator(updatedBy);
        validateBulkUpdateRequest(request);

        List<ApplicationSetting> lockedSettings =
                applicationSettingRepository.findAllForUpdate();

        Map<SettingKey, ApplicationSetting> entityMap =
                buildEntityMap(lockedSettings);

        Map<SettingKey, String> proposedValues =
                buildValueMap(lockedSettings);

        Map<SettingKey, String> normalizedUpdates =
                new EnumMap<>(SettingKey.class);

        for (BulkUpdateSettingsRequest.SettingUpdate update
                : request.getSettings()) {

            SettingKey key = update.getSettingKey();

            ApplicationSetting setting = entityMap.get(key);

            validateVersion(
                    setting,
                    update.getVersion()
            );

            String normalizedValue =
                    settingValidator.validateAndNormalize(
                            key,
                            update.getSettingValue()
                    );

            normalizedUpdates.put(key, normalizedValue);
            proposedValues.put(key, normalizedValue);
        }

        dependencyValidator.validateDependencies(
                proposedValues
        );

        List<ApplicationSetting> updatedSettings =
                new ArrayList<>();

        for (Map.Entry<SettingKey, String> entry
                : normalizedUpdates.entrySet()) {

            ApplicationSetting setting =
                    entityMap.get(entry.getKey());

            applySettingChange(
                    setting,
                    entry.getValue(),
                    updatedBy
            );

            updatedSettings.add(setting);
        }

        List<ApplicationSetting> savedSettings =
                applicationSettingRepository
                        .saveAllAndFlush(updatedSettings);

        return mapToResponses(savedSettings);
    }


    // ==========================================
    // 31. RESET INDIVIDUAL SETTING
    // ==========================================

    @Transactional
    @PreAuthorize(
            "hasRole('ADMIN') and #p2 == authentication.name"
    )
    public ApplicationSettingResponse resetSetting(
            SettingKey key,
            Long version,
            String updatedBy
    ) {

        validateSettingKey(key);
        validateAdministrator(updatedBy);

        settingValidator.validateEditable(key);

        List<ApplicationSetting> lockedSettings =
                applicationSettingRepository.findAllForUpdate();

        Map<SettingKey, ApplicationSetting> entityMap =
                buildEntityMap(lockedSettings);

        ApplicationSetting setting = entityMap.get(key);

        validateVersion(setting, version);

        String defaultValue =
                settingValidator.validateDefaultValue(key);

        Map<SettingKey, String> proposedValues =
                buildValueMap(lockedSettings);

        proposedValues.put(key, defaultValue);

        dependencyValidator.validateDependencies(
                proposedValues
        );

        applySettingChange(
                setting,
                defaultValue,
                updatedBy
        );

        return mapToResponse(
                applicationSettingRepository.saveAndFlush(setting)
        );
    }


    // ==========================================
    // 32. RESET CATEGORY SETTINGS
    // ==========================================

    @Transactional
    @PreAuthorize(
            "hasRole('ADMIN') and #p2 == authentication.name"
    )
    public SettingCategoryResponse resetCategory(
            SettingCategory category,
            Map<SettingKey, Long> versions,
            String updatedBy
    ) {

        validateCategory(category);
        validateAdministrator(updatedBy);

        if (versions == null) {

            throw new InvalidSettingValueException(
                    "Configuration versions are required"
            );
        }

        List<ApplicationSetting> lockedSettings =
                applicationSettingRepository.findAllForUpdate();

        Map<SettingKey, ApplicationSetting> entityMap =
                buildEntityMap(lockedSettings);

        Map<SettingKey, String> proposedValues =
                buildValueMap(lockedSettings);

        Set<SettingKey> editableKeys =
                EnumSet.noneOf(SettingKey.class);

        for (SettingKey key : SettingKey.values()) {

            if (key.getCategory() == category
                    && key.isEditable()) {

                editableKeys.add(key);
            }
        }

        if (!versions.keySet().equals(editableKeys)) {

            throw new InvalidSettingValueException(
                    "Versions must be provided for every "
                            + "editable setting in the category"
            );
        }

        for (SettingKey key : editableKeys) {

            ApplicationSetting setting = entityMap.get(key);

            validateVersion(
                    setting,
                    versions.get(key)
            );

            proposedValues.put(
                    key,
                    settingValidator.validateDefaultValue(key)
            );
        }

        dependencyValidator.validateDependencies(
                proposedValues
        );

        List<ApplicationSetting> updatedSettings =
                new ArrayList<>();

        for (SettingKey key : editableKeys) {

            ApplicationSetting setting = entityMap.get(key);

            applySettingChange(
                    setting,
                    proposedValues.get(key),
                    updatedBy
            );

            updatedSettings.add(setting);
        }

        applicationSettingRepository
                .saveAllAndFlush(updatedSettings);

        return buildCategoryResponse(
                category,
                mapToResponses(lockedSettings)
        );
    }


    // ==========================================
    // 33. RESOLVE SUPPORTED PAYMENT METHODS
    // UPDATED: DELEGATE TO PAYMENT CONFIGURATION
    // ==========================================

    private List<PaymentMethod> resolveSupportedPaymentMethods(
            ApplicationSettingSnapshot snapshot
    ) {

        return paymentConfigurationService
                .getSupportedPaymentMethods(snapshot);
    }


    // ==========================================
    // 34. GET SUPPORTED PAYMENT METHODS
    // ==========================================

    public List<PaymentMethod> getSupportedPaymentMethods() {

        ApplicationSettingSnapshot snapshot =
                getSnapshot();

        return resolveSupportedPaymentMethods(snapshot);
    }


    // ==========================================
    // 35. CHECK PAYMENT METHOD AVAILABILITY
    // UPDATED: DELEGATE TO PAYMENT CONFIGURATION
    // ==========================================

    public boolean isPaymentMethodAvailable(
            PaymentMethod paymentMethod
    ) {

        if (paymentMethod == null) {

            return false;
        }

        ApplicationSettingSnapshot snapshot =
                getSnapshot();

        return paymentConfigurationService
                .isPaymentMethodAvailable(
                        paymentMethod,
                        snapshot
                );
    }


    // ==========================================
    // 36. CHECK CHECKOUT AVAILABILITY
    // UPDATED: DELEGATE TO PAYMENT CONFIGURATION
    // ==========================================

    public boolean isCheckoutAvailable() {

        ApplicationSettingSnapshot snapshot =
                getSnapshot();

        return paymentConfigurationService
                .isCheckoutAvailable(snapshot);
    }


    // ==========================================
    // 37. GET PUBLIC CONFIGURATION
    // UPDATED: CENTRALIZED CHECKOUT AVAILABILITY
    // ==========================================

    public PublicConfigurationResponse getPublicConfiguration() {

        ApplicationSettingSnapshot snapshot =
                getSnapshot();

        List<PaymentMethod> supportedPaymentMethods =
                resolveSupportedPaymentMethods(snapshot);

        PublicConfigurationResponse response =
                new PublicConfigurationResponse();


        // General configuration

        response.setStoreName(
                snapshot.getStoreName()
        );

        response.setCurrency(
                snapshot.getCurrency()
        );

        response.setMaintenanceMode(
                snapshot.isMaintenanceMode()
        );


        // Shipping configuration

        response.setShippingEnabled(
                snapshot.isShippingEnabled()
        );

        response.setDefaultShippingCharge(
                snapshot.getDefaultShippingCharge()
        );

        response.setFreeShippingEnabled(
                snapshot.isShippingEnabled()
                        && snapshot.isFreeShippingEnabled()
        );

        response.setFreeShippingThreshold(
                snapshot.getFreeShippingThreshold()
        );


        // Tax configuration

        response.setTaxEnabled(
                snapshot.isTaxEnabled()
        );

        response.setDefaultTaxPercentage(
                snapshot.getDefaultTaxPercentage()
        );


        // Payment configuration

        response.setSupportedPaymentMethods(
                supportedPaymentMethods
        );

        response.setMinimumOrderAmount(
                snapshot.getMinimumOrderAmount()
        );

        response.setMaximumOrderAmount(
                snapshot.getMaximumOrderAmount()
        );


        // Product configuration

        response.setProductDiscountEnabled(
                snapshot.isProductDiscountEnabled()
        );


        // Cart configuration

        response.setMaxCartItems(
                snapshot.getMaxCartItems()
        );

        response.setMaxQuantityPerItem(
                snapshot.getMaxQuantityPerItem()
        );

        response.setCouponEnabled(
                snapshot.isCouponEnabled()
        );

        response.setCheckoutEnabled(
                paymentConfigurationService
                        .isCheckoutAvailable(snapshot)
        );

        return response;
    }
}