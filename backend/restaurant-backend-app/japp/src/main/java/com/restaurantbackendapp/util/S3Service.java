package com.restaurantbackendapp.util;

@Module
public class S3SignedUrl {

    public static String SignedUrl(String photoUrl) {
        String myBucket = "your-bucket-name";
        String myKey = "dish/dish_1.png";
        int signedUrlExpireSeconds = 60;


        return "";
    }
}
