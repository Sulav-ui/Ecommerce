package com.ecommerce.config;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.entity.ApplicationSetting;
import com.ecommerce.enums.SettingKey;
import com.ecommerce.repository.ApplicationSettingRepository;
import com.ecommerce.util.ApplicationSettingValidator;
import com.ecommerce.util.SettingDependencyValidator;

import lombok.RequiredArgsConstructor;

@Component
@Order(1)
@RequiredArgsConstructor
public class ApplicationSettingInitializer
        implements ApplicationRunner {

    // ==========================================
    // 1. LOGGER
    // ==========================================

    private static final Logger logger =
            LoggerFactory.getLogger(
                    ApplicationSettingInitializer.class
            );


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final ApplicationSettingRepository
            applicationSettingRepository;

    private final ApplicationSettingValidator
            settingValidator;

    private final SettingDependencyValidator
            dependencyValidator;


    // ==========================================
    // 3. INITIALIZE APPLICATION SETTINGS
    // ==========================================

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        logger.info(
                "Initializing application configuration"
        );

        List<ApplicationSetting> existingSettings =
                applicationSettingRepository
                        .findAllForUpdate();

        Map<SettingKey, ApplicationSetting> existingMap =
                buildExistingSettingsMap(existingSettings);

        List<ApplicationSetting> settingsToSave =
                new ArrayList<>();

        Map<SettingKey, String> configurationValues =
                new EnumMap<>(SettingKey.class);

        int createdCount = 0;

        int updatedCount = 0;

        int unchangedCount = 0;

        for (SettingKey key : SettingKey.values()) {

            String defaultValue =
                    settingValidator.validateDefaultValue(key);

            ApplicationSetting setting =
                    existingMap.get(key);

            if (setting == null) {

                setting = createDefaultSetting(
                        key,
                        defaultValue
                );

                settingsToSave.add(setting);

                createdCount++;

            } else {

                boolean modified =
                        synchronizeMetadata(
                                setting,
                                key,
                                defaultValue
                        );

                if (modified) {

                    settingsToSave.add(setting);

                    updatedCount++;

                } else {

                    unchangedCount++;
                }
            }

            configurationValues.put(
                    key,
                    setting.getSettingValue()
            );
        }

        dependencyValidator.validateDependencies(
                configurationValues
        );

        if (!settingsToSave.isEmpty()) {

            applicationSettingRepository
                    .saveAllAndFlush(settingsToSave);
        }

        logger.info(
                "Application configuration initialized. "
                        + "Total: {}, Created: {}, "
                        + "Updated: {}, Unchanged: {}",
                SettingKey.values().length,
                createdCount,
                updatedCount,
                unchangedCount
        );
    }


    // ==========================================
    // 4. BUILD EXISTING SETTINGS MAP
    // ==========================================

    private Map<SettingKey, ApplicationSetting>
            buildExistingSettingsMap(
                    List<ApplicationSetting> settings
            ) {

        Map<SettingKey, ApplicationSetting> result =
                new EnumMap<>(SettingKey.class);

        for (ApplicationSetting setting : settings) {

            SettingKey key =
                    setting.getSettingKey();

            if (key == null) {

                throw new IllegalStateException(
                        "Application setting contains a null key"
                );
            }

            ApplicationSetting previous =
                    result.put(key, setting);

            if (previous != null) {

                throw new IllegalStateException(
                        "Duplicate application setting: "
                                + key
                );
            }
        }

        return result;
    }


    // ==========================================
    // 5. CREATE DEFAULT CONFIGURATION
    // ==========================================

    private ApplicationSetting createDefaultSetting(
            SettingKey key,
            String defaultValue
    ) {

        ApplicationSetting setting =
                ApplicationSetting.fromSettingKey(key);

        setting.setSettingValue(defaultValue);

        setting.setDefaultValue(defaultValue);

        setting.setUpdatedBy("SYSTEM");

        logger.debug(
                "Creating missing application setting: {}",
                key
        );

        return setting;
    }


    // ==========================================
    // 6. SYNCHRONIZE CONFIGURATION METADATA
    // ==========================================

    private boolean synchronizeMetadata(
            ApplicationSetting setting,
            SettingKey key,
            String defaultValue
    ) {

        boolean modified = false;


        // --------------------------------------
        // Synchronize default value
        // --------------------------------------

        if (!Objects.equals(
                setting.getDefaultValue(),
                defaultValue
        )) {

            setting.setDefaultValue(defaultValue);

            modified = true;
        }


        // --------------------------------------
        // Synchronize category
        // --------------------------------------

        if (setting.getCategory()
                != key.getCategory()) {

            setting.setCategory(
                    key.getCategory()
            );

            modified = true;
        }


        // --------------------------------------
        // Synchronize data type
        // --------------------------------------

        if (setting.getDataType()
                != key.getDataType()) {

            setting.setDataType(
                    key.getDataType()
            );

            modified = true;
        }


        // --------------------------------------
        // Synchronize description
        // --------------------------------------

        if (!Objects.equals(
                setting.getDescription(),
                key.getDescription()
        )) {

            setting.setDescription(
                    key.getDescription()
            );

            modified = true;
        }


        // --------------------------------------
        // Synchronize editability
        // --------------------------------------

        if (setting.isEditable()
                != key.isEditable()) {

            setting.setEditable(
                    key.isEditable()
            );

            modified = true;
        }


        // --------------------------------------
        // Synchronize public visibility
        // --------------------------------------

        if (setting.isPublicVisible()
                != key.isPublicVisible()) {

            setting.setPublicVisible(
                    key.isPublicVisible()
            );

            modified = true;
        }


        // --------------------------------------
        // Restore protected settings
        // --------------------------------------

        if (!key.isEditable()) {

            if (!Objects.equals(
                    setting.getSettingValue(),
                    defaultValue
            )) {

                setting.setSettingValue(
                        defaultValue
                );

                setting.setUpdatedBy("SYSTEM");

                modified = true;

                logger.warn(
                        "Restored protected application setting: {}",
                        key
                );
            }

        } else {

            // ----------------------------------
            // Preserve and normalize editable values
            // ----------------------------------

            String normalizedValue =
                    settingValidator.validateAndNormalize(
                            key,
                            setting.getSettingValue()
                    );

            if (!Objects.equals(
                    setting.getSettingValue(),
                    normalizedValue
            )) {

                setting.setSettingValue(
                        normalizedValue
                );

                setting.setUpdatedBy("SYSTEM");

                modified = true;
            }
        }

        return modified;
    }
}