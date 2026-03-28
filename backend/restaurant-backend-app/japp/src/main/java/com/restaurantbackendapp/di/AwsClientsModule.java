package com.restaurantbackendapp.di;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.ses.SesClient;

@Module
public class AwsClientsModule {
    @Provides
    CognitoIdentityProviderClient provideCognitoIdentityProviderClient() {
        String regionStr = System.getenv("REGION");

        if (regionStr == null || regionStr.isBlank()) {
            System.out.println("WARNING: REGION env variable missing. Defaulting to eu-north-1");
            regionStr = "eu-north-1";
        }
        return CognitoIdentityProviderClient.builder().region(Region.of(regionStr)).build();
    }

    @Provides
    DynamoDbClient provideDynamoDbClient() {
        String regionStr = System.getenv("REGION");

        if (regionStr == null || regionStr.isBlank()) {
            System.out.println("WARNING: REGION env variable missing. Defaulting to eu-north-1");
            regionStr = "eu-north-1";
        }
        return DynamoDbClient.builder().region(Region.of(regionStr)).build();
    }

    @Provides
    S3Presigner provideS3Presigner() {
        String regionStr = System.getenv("REGION");

        if (regionStr == null || regionStr.isBlank()) {
            System.out.println("WARNING: REGION env variable missing. Defaulting to eu-north-1");
            regionStr = "eu-north-1";
        }
        return S3Presigner.builder()
                .region(Region.of(regionStr))
                .build();
    }
    @Provides
    S3Client provideS3Client() {
        String regionStr = System.getenv("REGION");

        if (regionStr == null || regionStr.isBlank()) {
            System.out.println("WARNING: REGION env variable missing. Defaulting to eu-north-1");
            regionStr = "eu-north-1";
        }
        return S3Client.builder()
                .region(Region.of(regionStr))
                .build();
    }

    @Provides
    public SchedulerClient provideSchedulerClient() {
        String regionStr = System.getenv("REGION");

        if (regionStr == null || regionStr.isBlank()) {
            System.out.println("WARNING: REGION env variable missing. Defaulting to eu-north-1");
            regionStr = "eu-north-1";
        }
        return SchedulerClient.builder()
                .region(Region.of(regionStr))
                .build();
    }

    @Provides
    public SqsClient provideSqsClient() {
        String regionStr = System.getenv("REGION");

        if (regionStr == null || regionStr.isBlank()) {
            System.out.println("WARNING: REGION env variable missing. Defaulting to eu-north-1");
            regionStr = "eu-north-1";
        }
        return SqsClient.builder()
                .region(Region.of(regionStr))
                .build();
    }

    @Provides
    public SesClient provideSesClient() {
        String regionStr = System.getenv("REGION");
        if (regionStr == null || regionStr.isBlank()) {
            regionStr = "eu-north-1";
        }
        return SesClient.builder()
                .region(Region.of(regionStr))
                .build();
    }
}
