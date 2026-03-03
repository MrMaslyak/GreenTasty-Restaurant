package com.restaurantbackendapp.di;

import com.restaurantbackendapp.di.annotation.CognitoClientId;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.di.annotation.UserPoolId;
import dagger.Module;
import dagger.Provides;

@Module
public class ConfigModule {
    @Provides
    @CognitoClientId
    String provideCognitoClientId() {
        return System.getenv("COGNITO_CLIENT_ID");
    }

    @Provides
    @UserPoolId
    String provideCognitoUserPoolId() {
        return System.getenv("COGNITO_USER_POOL_ID");
    }

    @Provides
    @TablePrefix
    String provideTablePrefix() {
        var envPrefix = System.getenv("TABLE_PREFIX");
        return envPrefix != null ? envPrefix : "dev";
    }
}
