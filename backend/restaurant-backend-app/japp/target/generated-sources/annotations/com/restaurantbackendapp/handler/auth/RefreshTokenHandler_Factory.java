package com.restaurantbackendapp.handler.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;

@ScopeMetadata
@QualifierMetadata("com.restaurantbackendapp.di.annotation.CognitoClientId")
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class RefreshTokenHandler_Factory implements Factory<RefreshTokenHandler> {
  private final Provider<String> cognitoClientIdProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<CognitoIdentityProviderClient> cognitoClientProvider;

  private RefreshTokenHandler_Factory(Provider<String> cognitoClientIdProvider,
      Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider) {
    this.cognitoClientIdProvider = cognitoClientIdProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.cognitoClientProvider = cognitoClientProvider;
  }

  @Override
  public RefreshTokenHandler get() {
    return newInstance(cognitoClientIdProvider.get(), objectMapperProvider.get(), cognitoClientProvider.get());
  }

  public static RefreshTokenHandler_Factory create(Provider<String> cognitoClientIdProvider,
      Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider) {
    return new RefreshTokenHandler_Factory(cognitoClientIdProvider, objectMapperProvider, cognitoClientProvider);
  }

  public static RefreshTokenHandler newInstance(String cognitoClientId, ObjectMapper objectMapper,
      CognitoIdentityProviderClient cognitoClient) {
    return new RefreshTokenHandler(cognitoClientId, objectMapper, cognitoClient);
  }
}
