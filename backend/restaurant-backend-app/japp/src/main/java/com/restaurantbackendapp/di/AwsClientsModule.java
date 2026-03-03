package com.restaurantbackendapp.di;

import dagger.Module;
import dagger.Provides;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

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
}
