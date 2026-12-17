package com.ecommerce.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.ecommerce.enums.CheckoutIssueSeverity;
import com.ecommerce.enums.CheckoutValidationCode;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class CheckoutValidationResponse {

    private final List<CheckoutValidationIssue> issues =
            new ArrayList<>();


    // ==========================================
    // 1. ADD VALIDATION ISSUE
    // ==========================================

    public void addIssue(CheckoutValidationIssue issue) {

        Objects.requireNonNull(
                issue,
                "Validation issue is required");

        Objects.requireNonNull(
                issue.getCode(),
                "Validation code is required");

        Objects.requireNonNull(
                issue.getSeverity(),
                "Validation severity is required");

        issues.add(issue);
    }


    // ==========================================
    // 2. ADD ERROR
    // ==========================================

    public void addError(
            CheckoutValidationCode code,
            String field,
            String message) {

        addIssue(new CheckoutValidationIssue(
                code,
                CheckoutIssueSeverity.ERROR,
                field,
                message,
                null,
                null));
    }


    // ==========================================
    // 3. ADD PRODUCT ERROR
    // ==========================================

    public void addProductError(
            CheckoutValidationCode code,
            String field,
            String message,
            Long productId,
            Long cartItemId) {

        addIssue(new CheckoutValidationIssue(
                code,
                CheckoutIssueSeverity.ERROR,
                field,
                message,
                productId,
                cartItemId));
    }


    // ==========================================
    // 4. ADD WARNING
    // ==========================================

    public void addWarning(
            CheckoutValidationCode code,
            String field,
            String message) {

        addIssue(new CheckoutValidationIssue(
                code,
                CheckoutIssueSeverity.WARNING,
                field,
                message,
                null,
                null));
    }


    // ==========================================
    // 5. ADD PRODUCT WARNING
    // ==========================================

    public void addProductWarning(
            CheckoutValidationCode code,
            String field,
            String message,
            Long productId,
            Long cartItemId) {

        addIssue(new CheckoutValidationIssue(
                code,
                CheckoutIssueSeverity.WARNING,
                field,
                message,
                productId,
                cartItemId));
    }


    // ==========================================
    // 6. ADD INFORMATION
    // ==========================================

    public void addInfo(
            CheckoutValidationCode code,
            String field,
            String message) {

        addIssue(new CheckoutValidationIssue(
                code,
                CheckoutIssueSeverity.INFO,
                field,
                message,
                null,
                null));
    }


    // ==========================================
    // 7. GET ERRORS
    // ==========================================

    public List<CheckoutValidationIssue> getErrors() {

        return issues.stream()
                .filter(issue ->
                        issue.getSeverity()
                                == CheckoutIssueSeverity.ERROR)
                .toList();
    }


    // ==========================================
    // 8. GET WARNINGS
    // ==========================================

    public List<CheckoutValidationIssue> getWarnings() {

        return issues.stream()
                .filter(issue ->
                        issue.getSeverity()
                                == CheckoutIssueSeverity.WARNING)
                .toList();
    }


    // ==========================================
    // 9. GET INFORMATION
    // ==========================================

    public List<CheckoutValidationIssue> getInformation() {

        return issues.stream()
                .filter(issue ->
                        issue.getSeverity()
                                == CheckoutIssueSeverity.INFO)
                .toList();
    }


    // ==========================================
    // 10. GET ALL ISSUES
    // ==========================================

    public List<CheckoutValidationIssue> getIssues() {

        return List.copyOf(issues);
    }


    // ==========================================
    // 11. GET ERROR COUNT
    // ==========================================

    public long getErrorCount() {

        return issues.stream()
                .filter(issue ->
                        issue.getSeverity()
                                == CheckoutIssueSeverity.ERROR)
                .count();
    }


    // ==========================================
    // 12. GET WARNING COUNT
    // ==========================================

    public long getWarningCount() {

        return issues.stream()
                .filter(issue ->
                        issue.getSeverity()
                                == CheckoutIssueSeverity.WARNING)
                .count();
    }


    // ==========================================
    // 13. GET INFORMATION COUNT
    // ==========================================

    public long getInformationCount() {

        return issues.stream()
                .filter(issue ->
                        issue.getSeverity()
                                == CheckoutIssueSeverity.INFO)
                .count();
    }


    // ==========================================
    // 14. GET TOTAL ISSUE COUNT
    // ==========================================

    public int getTotalIssueCount() {

        return issues.size();
    }


    // ==========================================
    // 15. CHECK WHETHER ERRORS EXIST
    // ==========================================

    public boolean hasErrors() {

        return getErrorCount() > 0;
    }


    // ==========================================
    // 16. CHECK CHECKOUT ELIGIBILITY
    // ==========================================

    public boolean isCheckoutEligible() {

        return !hasErrors();
    }


    // ==========================================
    // 17. MERGE VALIDATION RESULTS
    // ==========================================

    public void merge(
            CheckoutValidationResponse validationResponse) {

        if (validationResponse == null
                || validationResponse == this) {

            return;
        }

        validationResponse.getIssues()
                .forEach(this::addIssue);
    }
}