package com.ecommerce.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.security.access.AccessDeniedException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    GlobalExceptionHandler.class
            );


    // ==========================================
    // 1. NOT FOUND EXCEPTIONS - 404
    // ==========================================

    @ExceptionHandler({

        AddressNotFoundException.class,

        CategoryNotFoundException.class,

        ProductNotFoundException.class,

        InventoryNotFoundException.class,

        CartNotFoundException.class,

        CartItemNotFoundException.class,

        OrderNotFoundException.class,

        StockReservationNotFoundException.class,

        PaymentNotFoundException.class,

        PaymentTransactionNotFoundException.class,

        PaymentRefundNotFoundException.class,

        WishlistItemNotFoundException.class,

        ReviewNotFoundException.class,

        CouponNotFoundException.class,

        CouponUsageNotFoundException.class,

        NotificationNotFoundException.class,

        ShipmentNotFoundException.class,

        SettingNotFoundException.class,

        OrderCancellationNotFoundException.class

    })
    public ResponseEntity<ErrorResponse> handleNotFound(

            Exception ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.NOT_FOUND,

                ex.getMessage(),

                request
        );
    }


    // ==========================================
    // 2. CONFLICT EXCEPTIONS - 409
    // ==========================================

    @ExceptionHandler({

        DuplicateEmailException.class,

        DuplicateCategoryException.class,

        DuplicateSkuException.class,

        InactiveCategoryException.class,

        DuplicateInventoryException.class,

        InsufficientStockException.class,

        InvalidStockOperationException.class,

        ProductUnavailableException.class,

        EmptyCartException.class,

        InvalidOrderStatusException.class,

        OrderCancellationException.class,

        InvalidReservationStatusException.class,

        IdempotencyConflictException.class,

        InvalidPaymentStatusException.class,

        InvalidRefundAmountException.class,

        PaymentProcessingException.class,

        DuplicateWishlistItemException.class,

        DuplicateReviewException.class,

        InvalidReviewStatusException.class,

        DuplicateCouponCodeException.class,

        CouponExpiredException.class,

        CouponNotAvailableException.class,

        CouponUsageLimitExceededException.class,

        CustomerCouponLimitExceededException.class,

        InvalidCouponUsageStatusException.class,

        InvalidNotificationStatusException.class,

        DuplicateShipmentException.class,

        DuplicateTrackingNumberException.class,

        InvalidShipmentStatusException.class,

        OrderCancellationNotAllowedException.class,

        DuplicateOrderCancellationException.class

    })
    public ResponseEntity<ErrorResponse> handleConflict(

            Exception ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.CONFLICT,

                ex.getMessage(),

                request
        );
    }


    // ==========================================
    // 3. BAD REQUEST EXCEPTIONS - 400
    // ==========================================

    @ExceptionHandler({

        IllegalArgumentException.class,

        InvalidPaymentMethodException.class,

        InvalidCouponException.class,

        MinimumOrderAmountException.class,

        InvalidNotificationException.class,

        InvalidSettingValueException.class

    })
    public ResponseEntity<ErrorResponse> handleBadRequest(

            Exception ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.BAD_REQUEST,

                ex.getMessage(),

                request
        );
    }


    // ==========================================
    // 4. INVALID CREDENTIALS - 401
    // ==========================================

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCredentials(

            InvalidCredentialsException ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.UNAUTHORIZED,

                ex.getMessage(),

                request
        );
    }


    // ==========================================
    // 5. UNVERIFIED PURCHASE - 403
    // ==========================================

    @ExceptionHandler(UnverifiedPurchaseException.class)
    public ResponseEntity<ErrorResponse> handleUnverifiedPurchase(

            UnverifiedPurchaseException ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.FORBIDDEN,

                ex.getMessage(),

                request
        );
    }


    // ==========================================
    // 6. ACCESS DENIED - 403
    // ==========================================

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(

            AccessDeniedException ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.FORBIDDEN,

                "You do not have permission to access this resource",

                request
        );
    }


    // ==========================================
    // 7. PAYMENT GATEWAY EXCEPTION - 502
    // ==========================================

    @ExceptionHandler(PaymentGatewayException.class)
    public ResponseEntity<ErrorResponse> handlePaymentGatewayException(

            PaymentGatewayException ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.BAD_GATEWAY,

                "Payment gateway is temporarily unavailable. "
                        + "Please check your payment status before retrying.",

                request
        );
    }


    // ==========================================
    // 8. INVALID WEBHOOK SIGNATURE - 400
    // ==========================================

    @ExceptionHandler(InvalidWebhookSignatureException.class)
    public ResponseEntity<ErrorResponse> handleInvalidWebhookSignature(

            InvalidWebhookSignatureException ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.BAD_REQUEST,

                "Invalid webhook signature",

                request
        );
    }


    // ==========================================
    // 9. RESPONSE STATUS EXCEPTION
    // ==========================================

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(

            ResponseStatusException ex,

            HttpServletRequest request
    ) {

        HttpStatusCode status =
                ex.getStatusCode();

        String message =
                ex.getReason();

        if (message == null || message.isBlank()) {

            message = resolveReasonPhrase(status);
        }

        return buildErrorResponse(

                status,

                message,

                request
        );
    }


    // ==========================================
    // 10. DTO VALIDATION EXCEPTIONS - 400
    // ==========================================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(

            MethodArgumentNotValidException ex
    ) {

        Map<String, String> errors =
                new HashMap<>();

        ex.getBindingResult()
                .getFieldErrors()
                .forEach(error -> errors.put(

                        error.getField(),

                        error.getDefaultMessage()
                ));

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(errors);
    }


    // ==========================================
    // 11. INVALID REQUEST PARAMETER TYPE - 400
    // ==========================================

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(

            MethodArgumentTypeMismatchException ex,

            HttpServletRequest request
    ) {

        String message =
                "Invalid value for parameter: "
                        + ex.getName();

        return buildErrorResponse(

                HttpStatus.BAD_REQUEST,

                message,

                request
        );
    }


    // ==========================================
    // 12. MISSING REQUEST PARAMETER - 400
    // ==========================================

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(

            MissingServletRequestParameterException ex,

            HttpServletRequest request
    ) {

        String message =
                "Required parameter is missing: "
                        + ex.getParameterName();

        return buildErrorResponse(

                HttpStatus.BAD_REQUEST,

                message,

                request
        );
    }


    // ==========================================
    // 13. INVALID JSON REQUEST - 400
    // ==========================================

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequestBody(

            HttpMessageNotReadableException ex,

            HttpServletRequest request
    ) {

        return buildErrorResponse(

                HttpStatus.BAD_REQUEST,

                "Invalid or missing JSON request body",

                request
        );
    }


    // ==========================================
    // 14. OPTIMISTIC LOCKING EXCEPTION - 409
    // ==========================================

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLocking(

            OptimisticLockingFailureException ex,

            HttpServletRequest request
    ) {

        logger.warn(

                "Concurrent modification detected for {}",

                request.getRequestURI()
        );

        return buildErrorResponse(

                HttpStatus.CONFLICT,

                "The resource has been modified by another "
                        + "operation. Refresh and try again.",

                request
        );
    }


    // ==========================================
    // 15. PESSIMISTIC LOCKING EXCEPTION - 409
    // ==========================================

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handlePessimisticLocking(

            PessimisticLockingFailureException ex,

            HttpServletRequest request
    ) {

        logger.warn(

                "Database locking conflict for {}",

                request.getRequestURI()
        );

        return buildErrorResponse(

                HttpStatus.CONFLICT,

                "The resource is currently being modified "
                        + "by another operation. Please try again.",

                request
        );
    }


    // ==========================================
    // 16. INTERNAL APPLICATION STATE ERROR - 500
    // ==========================================

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalState(

            IllegalStateException ex,

            HttpServletRequest request
    ) {

        logger.error(

                "Internal application state error for {}",

                request.getRequestURI(),

                ex
        );

        return buildErrorResponse(

                HttpStatus.INTERNAL_SERVER_ERROR,

                "An internal application error occurred. "
                        + "Please try again later.",

                request
        );
    }


    // ==========================================
    // 17. CENTRALIZED ERROR RESPONSE BUILDER
    // ==========================================

    private ResponseEntity<ErrorResponse> buildErrorResponse(

            HttpStatusCode status,

            String message,

            HttpServletRequest request
    ) {

        String reasonPhrase =
                resolveReasonPhrase(status);

        String errorMessage =
                message == null || message.isBlank()

                        ? reasonPhrase

                        : message;

        ErrorResponse error = new ErrorResponse(

                LocalDateTime.now(),

                status.value(),

                reasonPhrase,

                errorMessage,

                request.getRequestURI()
        );

        return ResponseEntity
                .status(status)
                .body(error);
    }


    // ==========================================
    // 18. RESOLVE HTTP STATUS REASON
    // ==========================================

    private String resolveReasonPhrase(
            HttpStatusCode status) {

        HttpStatus httpStatus =
                HttpStatus.resolve(status.value());

        return httpStatus != null

                ? httpStatus.getReasonPhrase()

                : "HTTP " + status.value();
    }

}