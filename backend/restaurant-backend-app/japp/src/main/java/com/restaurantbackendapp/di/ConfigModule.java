package com.restaurantbackendapp.di;

import com.restaurantbackendapp.di.annotation.CognitoClientId;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.di.annotation.UserPoolId;
import com.restaurantbackendapp.util.S3Service;
import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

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

    @Provides
    S3Service provideS3Service(S3Presigner presigner) {
        return new S3Service(presigner, System.getenv("S3_BUCKET_IMAGE_NAME"));
    }
}
