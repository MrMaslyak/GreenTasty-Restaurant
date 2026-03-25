package com.restaurantbackendapp.di;

import dagger.Module;
import dagger.Provides;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.sqs.SqsClient;

@Module
public class AwsClientsModule {
    @Provides
    CognitoIdentityProviderClient provideCognitoIdentityProviderClient() {
        return CognitoIdentityProviderClient.builder().region(Region.of(System.getenv("REGION"))).build();
    }

    @Provides
    DynamoDbClient provideDynamoDbClient() {
        return DynamoDbClient.builder().region(Region.of(System.getenv("REGION"))).build();
    }

    @Provides
    S3Presigner provideS3Presigner() {
        return S3Presigner.builder()
                .region(Region.of(System.getenv("REGION")))
                .build();
    }
    @Provides
    S3Client provideS3Client() {
        return S3Client.builder()
                .region(Region.of(System.getenv("REGION")))
                .build();
    }

    @Provides
    public SchedulerClient provideSchedulerClient() {
        return SchedulerClient.builder()
                .region(Region.of(System.getenv("REGION")))
                .build();
    }

    @Provides
    public SqsClient provideSqsClient() {
        return SqsClient.builder()
                .region(Region.of(System.getenv("REGION")))
                .build();
    }
}
