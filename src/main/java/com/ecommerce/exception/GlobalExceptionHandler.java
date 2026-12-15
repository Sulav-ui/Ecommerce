package com.ecommerce.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateEmail(
            DuplicateEmailException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors = new HashMap<>();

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
    
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCredentials(
            InvalidCredentialsException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.UNAUTHORIZED.value(),
                "Unauthorized",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(error);
    }
    
    @ExceptionHandler(AddressNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleAddressNotFound(
            AddressNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
    
    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleCategoryNotFound(
            CategoryNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
    
    @ExceptionHandler(DuplicateCategoryException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateCategory(
            DuplicateCategoryException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleProductNotFound(
            ProductNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
    
    @ExceptionHandler(DuplicateSkuException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateSku(
            DuplicateSkuException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(InactiveCategoryException.class)
    public ResponseEntity<ErrorResponse> handleInactiveCategory(
            InactiveCategoryException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(InventoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleInventoryNotFound(
            InventoryNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
    
    @ExceptionHandler(DuplicateInventoryException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateInventory(
            DuplicateInventoryException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientStock(
            InsufficientStockException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(InvalidStockOperationException.class)
    public ResponseEntity<ErrorResponse> handleInvalidStockOperation(
            InvalidStockOperationException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    
    @ExceptionHandler(CartNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleCartNotFound(
            CartNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponse errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(errorResponse);
    }
    
    @ExceptionHandler(CartItemNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleCartItemNotFound(
            CartItemNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponse errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(errorResponse);
    }
    
    @ExceptionHandler(ProductUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleProductUnavailable(
            ProductUnavailableException ex,
            HttpServletRequest request) {

        ErrorResponse errorResponse = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(errorResponse);
    }
    
    @ExceptionHandler({
        OrderNotFoundException.class,
        StockReservationNotFoundException.class
    })
    public ResponseEntity<ErrorResponse> handleOrderNotFound(
            RuntimeException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
    
    @ExceptionHandler({
        EmptyCartException.class,
        InvalidOrderStatusException.class,
        OrderCancellationException.class,
        InvalidReservationStatusException.class,
        IdempotencyConflictException.class
    })
    public ResponseEntity<ErrorResponse> handleOrderConflict(
            RuntimeException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(InvalidPaymentMethodException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPaymentMethod(
            InvalidPaymentMethodException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }
    
    @ExceptionHandler({
        PaymentNotFoundException.class,
        PaymentTransactionNotFoundException.class,
        PaymentRefundNotFoundException.class
    })
    public ResponseEntity<ErrorResponse> handlePaymentNotFound(
            RuntimeException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
    
    @ExceptionHandler({
        InvalidPaymentStatusException.class,
        InvalidRefundAmountException.class,
        PaymentProcessingException.class
    })
    public ResponseEntity<ErrorResponse> handlePaymentConflict(
            RuntimeException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(error);
    }
    
    @ExceptionHandler(PaymentGatewayException.class)
    public ResponseEntity<ErrorResponse> handlePaymentGatewayException(
            PaymentGatewayException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_GATEWAY.value(),
                HttpStatus.BAD_GATEWAY.getReasonPhrase(),
                "Payment gateway is temporarily unavailable. "
                        + "Please check your payment status before retrying.",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(error);
    }
    
    @ExceptionHandler(InvalidWebhookSignatureException.class)
    public ResponseEntity<ErrorResponse> handleInvalidWebhookSignature(
            InvalidWebhookSignatureException ex,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Invalid webhook signature",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(error);
    }
    
 // ==========================================
 // HANDLE DUPLICATE WISHLIST ITEM
 // ==========================================

	 @ExceptionHandler(DuplicateWishlistItemException.class)
	 public ResponseEntity<ErrorResponse> handleDuplicateWishlistItem(
	
	         DuplicateWishlistItemException ex,
	
	         HttpServletRequest request) {
	
	     ErrorResponse error = new ErrorResponse(
	
	             LocalDateTime.now(),
	
	             HttpStatus.CONFLICT.value(),
	
	             HttpStatus.CONFLICT.getReasonPhrase(),
	
	             ex.getMessage(),
	
	             request.getRequestURI()
	     );
	
	     return ResponseEntity
	             .status(HttpStatus.CONFLICT)
	             .body(error);
	 }
	 
	// ==========================================
	// HANDLE WISHLIST ITEM NOT FOUND
	// ==========================================

	@ExceptionHandler(WishlistItemNotFoundException.class)
	public ResponseEntity<ErrorResponse> handleWishlistItemNotFound(

	        WishlistItemNotFoundException ex,

	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.NOT_FOUND.value(),

	            HttpStatus.NOT_FOUND.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.NOT_FOUND)
	            .body(error);
	}
	
	// ==========================================
	// HANDLE REVIEW NOT FOUND
	// ==========================================

	@ExceptionHandler(ReviewNotFoundException.class)
	public ResponseEntity<ErrorResponse> handleReviewNotFound(

	        ReviewNotFoundException ex,

	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.NOT_FOUND.value(),

	            HttpStatus.NOT_FOUND.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.NOT_FOUND)
	            .body(error);
	}
	
	// ==========================================
	// HANDLE DUPLICATE REVIEW
	// ==========================================

	@ExceptionHandler(DuplicateReviewException.class)
	public ResponseEntity<ErrorResponse> handleDuplicateReview(

	        DuplicateReviewException ex,

	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.CONFLICT.value(),

	            HttpStatus.CONFLICT.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.CONFLICT)
	            .body(error);
	}
	
	// ==========================================
	// HANDLE UNVERIFIED PURCHASE
	// ==========================================

	@ExceptionHandler(UnverifiedPurchaseException.class)
	public ResponseEntity<ErrorResponse> handleUnverifiedPurchase(

	        UnverifiedPurchaseException ex,

	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.FORBIDDEN.value(),

	            HttpStatus.FORBIDDEN.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.FORBIDDEN)
	            .body(error);
	}
	
	// ==========================================
	// HANDLE INVALID REVIEW STATUS
	// ==========================================

	@ExceptionHandler(InvalidReviewStatusException.class)
	public ResponseEntity<ErrorResponse> handleInvalidReviewStatus(

	        InvalidReviewStatusException ex,

	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.CONFLICT.value(),

	            HttpStatus.CONFLICT.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.CONFLICT)
	            .body(error);
	}
	
	// ==========================================
	// COUPON NOT FOUND EXCEPTIONS
	// ==========================================

	@ExceptionHandler({
	    CouponNotFoundException.class,
	    CouponUsageNotFoundException.class
	})
	public ResponseEntity<ErrorResponse> handleCouponNotFound(

	        RuntimeException ex,
	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.NOT_FOUND.value(),

	            HttpStatus.NOT_FOUND.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.NOT_FOUND)
	            .body(error);
	}
	
	// ==========================================
	// INVALID COUPON REQUEST EXCEPTIONS
	// ==========================================

	@ExceptionHandler({
	    InvalidCouponException.class,
	    MinimumOrderAmountException.class
	})
	public ResponseEntity<ErrorResponse> handleInvalidCoupon(

	        RuntimeException ex,
	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.BAD_REQUEST.value(),

	            HttpStatus.BAD_REQUEST.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.BAD_REQUEST)
	            .body(error);
	}
	
	// ==========================================
	// COUPON CONFLICT EXCEPTIONS
	// ==========================================

	@ExceptionHandler({
	    DuplicateCouponCodeException.class,
	    CouponExpiredException.class,
	    CouponNotAvailableException.class,
	    CouponUsageLimitExceededException.class,
	    CustomerCouponLimitExceededException.class,
	    InvalidCouponUsageStatusException.class
	})
	public ResponseEntity<ErrorResponse> handleCouponConflict(

	        RuntimeException ex,
	        HttpServletRequest request) {

	    ErrorResponse error = new ErrorResponse(

	            LocalDateTime.now(),

	            HttpStatus.CONFLICT.value(),

	            HttpStatus.CONFLICT.getReasonPhrase(),

	            ex.getMessage(),

	            request.getRequestURI()
	    );

	    return ResponseEntity
	            .status(HttpStatus.CONFLICT)
	            .body(error);
	}
	
	// ==========================================
	// NOTIFICATION NOT FOUND EXCEPTION
	// ==========================================

	@ExceptionHandler(NotificationNotFoundException.class)
	public ResponseEntity<ErrorResponse> handleNotificationNotFound(
	        NotificationNotFoundException ex,
	        HttpServletRequest request) {

	    ErrorResponse errorResponse = new ErrorResponse(
	            LocalDateTime.now(),
	            HttpStatus.NOT_FOUND.value(),
	            HttpStatus.NOT_FOUND.getReasonPhrase(),
	            ex.getMessage(),
	            request.getRequestURI()
	    );

	    return new ResponseEntity<>(
	            errorResponse,
	            HttpStatus.NOT_FOUND
	    );
	}
	
	// ==========================================
	// INVALID NOTIFICATION EXCEPTION
	// ==========================================

	@ExceptionHandler(InvalidNotificationException.class)
	public ResponseEntity<ErrorResponse> handleInvalidNotification(
	        InvalidNotificationException ex,
	        HttpServletRequest request) {

	    ErrorResponse errorResponse = new ErrorResponse(
	            LocalDateTime.now(),
	            HttpStatus.BAD_REQUEST.value(),
	            HttpStatus.BAD_REQUEST.getReasonPhrase(),
	            ex.getMessage(),
	            request.getRequestURI()
	    );

	    return new ResponseEntity<>(
	            errorResponse,
	            HttpStatus.BAD_REQUEST
	    );
	}
	
	// ==========================================
	// INVALID NOTIFICATION STATUS EXCEPTION
	// ==========================================

	@ExceptionHandler(InvalidNotificationStatusException.class)
	public ResponseEntity<ErrorResponse> handleInvalidNotificationStatus(
	        InvalidNotificationStatusException ex,
	        HttpServletRequest request) {

	    ErrorResponse errorResponse = new ErrorResponse(
	            LocalDateTime.now(),
	            HttpStatus.CONFLICT.value(),
	            HttpStatus.CONFLICT.getReasonPhrase(),
	            ex.getMessage(),
	            request.getRequestURI()
	    );

	    return new ResponseEntity<>(
	            errorResponse,
	            HttpStatus.CONFLICT
	    );
	}
	
	
}
