package com.ecommerce.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.ApplicationSettingResponse;
import com.ecommerce.dto.BulkUpdateSettingsRequest;
import com.ecommerce.dto.SettingCategoryResponse;
import com.ecommerce.dto.UpdateApplicationSettingRequest;

import com.ecommerce.enums.SettingCategory;
import com.ecommerce.enums.SettingKey;

import com.ecommerce.service.ApplicationSettingService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/settings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminConfigurationController {

    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final ApplicationSettingService
            applicationSettingService;


    // ==========================================
    // 2. GET ALL APPLICATION SETTINGS
    // ==========================================

    @GetMapping
    public ResponseEntity<List<ApplicationSettingResponse>>
            getAllSettings() {

        return ResponseEntity.ok(
                applicationSettingService.getAllSettings()
        );
    }


    // ==========================================
    // 3. GET INDIVIDUAL SETTING
    // ==========================================

    @GetMapping("/{settingKey}")
    public ResponseEntity<ApplicationSettingResponse>
            getSetting(

                    @PathVariable("settingKey")
                    SettingKey settingKey
            ) {

        return ResponseEntity.ok(
                applicationSettingService.getSetting(
                        settingKey
                )
        );
    }


    // ==========================================
    // 4. GET SETTINGS BY CATEGORY
    // ==========================================

    @GetMapping("/category/{category}")
    public ResponseEntity<List<ApplicationSettingResponse>>
            getSettingsByCategory(

                    @PathVariable("category")
                    SettingCategory category
            ) {

        return ResponseEntity.ok(
                applicationSettingService
                        .getSettingsByCategory(category)
        );
    }


    // ==========================================
    // 5. GET ALL CONFIGURATION CATEGORIES
    // ==========================================

    @GetMapping("/categories")
    public ResponseEntity<List<SettingCategoryResponse>>
            getAllCategories() {

        return ResponseEntity.ok(
                applicationSettingService
                        .getAllCategories()
        );
    }


    // ==========================================
    // 6. GET CATEGORY SUMMARY
    // ==========================================

    @GetMapping("/category/{category}/summary")
    public ResponseEntity<SettingCategoryResponse>
            getCategorySummary(

                    @PathVariable("category")
                    SettingCategory category
            ) {

        return ResponseEntity.ok(
                applicationSettingService
                        .getCategorySummary(category)
        );
    }


    // ==========================================
    // 7. GET EDITABLE SETTINGS
    // ==========================================

    @GetMapping("/editable")
    public ResponseEntity<List<ApplicationSettingResponse>>
            getEditableSettings() {

        return ResponseEntity.ok(
                applicationSettingService
                        .getEditableSettings()
        );
    }


    // ==========================================
    // 8. GET MODIFIED SETTINGS
    // ==========================================

    @GetMapping("/modified")
    public ResponseEntity<List<ApplicationSettingResponse>>
            getModifiedSettings() {

        return ResponseEntity.ok(
                applicationSettingService
                        .getModifiedSettings()
        );
    }


    // ==========================================
    // 9. UPDATE INDIVIDUAL SETTING
    // ==========================================

    @PutMapping("/{settingKey}")
    public ResponseEntity<ApplicationSettingResponse>
            updateSetting(

                    @PathVariable("settingKey")
                    SettingKey settingKey,

                    @Valid
                    @RequestBody
                    UpdateApplicationSettingRequest request,

                    Authentication authentication
            ) {

        ApplicationSettingResponse response =
                applicationSettingService.updateSetting(

                        settingKey,

                        request,

                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 10. BULK UPDATE SETTINGS
    // ==========================================

    @PutMapping("/bulk")
    public ResponseEntity<List<ApplicationSettingResponse>>
            bulkUpdateSettings(

                    @Valid
                    @RequestBody
                    BulkUpdateSettingsRequest request,

                    Authentication authentication
            ) {

        List<ApplicationSettingResponse> response =
                applicationSettingService.bulkUpdateSettings(

                        request,

                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 11. RESET INDIVIDUAL SETTING
    // ==========================================

    @PatchMapping("/{settingKey}/reset")
    public ResponseEntity<ApplicationSettingResponse>
            resetSetting(

                    @PathVariable("settingKey")
                    SettingKey settingKey,

                    @RequestParam("version")
                    Long version,

                    Authentication authentication
            ) {

        ApplicationSettingResponse response =
                applicationSettingService.resetSetting(

                        settingKey,

                        version,

                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 12. RESET CATEGORY SETTINGS
    // ==========================================

    @PatchMapping("/category/{category}/reset")
    public ResponseEntity<SettingCategoryResponse>
            resetCategory(

                    @PathVariable("category")
                    SettingCategory category,

                    @RequestBody
                    Map<SettingKey, Long> versions,

                    Authentication authentication
            ) {

        SettingCategoryResponse response =
                applicationSettingService.resetCategory(

                        category,

                        versions,

                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }
}