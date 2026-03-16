package com.restaurantbackendapp.util;

import jakarta.inject.Inject;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import java.time.Duration;

public class S3Service {

    private final S3Presigner presigner;
    private final String bucketName;

    @Inject
    public S3Service(S3Presigner presigner, String bucketName) {
        this.presigner = presigner;
        this.bucketName = bucketName;
    }

    public String generateSignedUrl(String photoUrl) {
        if (photoUrl == null || photoUrl.isEmpty()) {
            return "";
        }

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(photoUrl)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofDays(1))
                .getObjectRequest(getObjectRequest)
                .build();

        return presigner.presignGetObject(presignRequest).url().toString();
    }
}