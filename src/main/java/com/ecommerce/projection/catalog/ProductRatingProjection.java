package com.ecommerce.projection.catalog;


public interface ProductRatingProjection {


    Long getProductId();


    Double getAverageRating();


    Long getTotalReviews();

}