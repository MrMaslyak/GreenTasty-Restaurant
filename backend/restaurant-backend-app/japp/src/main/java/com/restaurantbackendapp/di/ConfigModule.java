package com.restaurantbackendapp.di;

import dagger.Module;
import dagger.Provides;

import javax.inject.Named;

@Module
public class ConfigModule {
    @Provides
    @Named("cognitoClientId")
    String provideCognitoClientId() {
        return System.getenv("COGNITO_CLIENT_ID");
    }

    @Provides
    @Named("userPoolId")
    String provideCognitoUserPoolId() {
        return System.getenv("COGNITO_USER_POOL_ID");
    }

    @Provides
    @Named("tablePrefix")
    String provideTablePrefix() {
        var envPrefix = System.getenv("TABLE_PREFIX");
        return envPrefix != null ? envPrefix : "dev";
    }
}
