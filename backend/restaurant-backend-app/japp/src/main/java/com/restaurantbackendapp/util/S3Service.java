package com.restaurantbackendapp.util;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import java.time.Duration;

public class S3Service {

    public static String generateSignedUrl(String photoUrl) {
        if(photoUrl.isEmpty()){
            return "";
        }

        String bucketName = System.getenv("S3_BUCKET_IMAGE_NAME");
        String region = System.getenv("REGION");

        S3Presigner presigner = S3Presigner.builder()
                .region(Region.of(region))
                .build();

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(photoUrl)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofDays(1))
                .getObjectRequest(getObjectRequest)
                .build();

        presigner.close();

        return presigner.presignGetObject(presignRequest).url().toString();
    }
}