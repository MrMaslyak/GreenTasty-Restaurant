package com.restaurantbackendapp.service;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import javax.inject.Inject;

public class S3Service {

    private final S3Client s3Client;
    private final String bucketName;

    @Inject
    public S3Service(S3Client s3Client) {
        this.s3Client = s3Client;
        this.bucketName = System.getenv("S3_BUCKET_IMAGE_NAME");
    }

    public String uploadPdf(String key, byte[] content) {
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .contentType("application/pdf")
                        .build(),
                RequestBody.fromBytes(content)
        );

        return String.format("https://%s.s3.amazonaws.com/%s", bucketName, key);
    }

    public String uploadToS3(String fileName, byte[] content) {
        String fullKey = "reports/" + fileName;
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(fullKey)
                        .contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        .build(),
                RequestBody.fromBytes(content)
        );
        return String.format("https://%s.s3.amazonaws.com/%s", bucketName, fullKey);
    }

    public byte[] downloadFromS3 (String fileName) {
        ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(
                GetObjectRequest.builder()
                        .bucket(bucketName)
                        .key(fileName)
                        .build()
        );
        return response.asByteArray();
    }
}