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
@QualifierMetadata({
    "com.restaurantbackendapp.di.annotation.CognitoClientId",
    "com.restaurantbackendapp.di.annotation.UserPoolId"
})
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
public final class SignInHandler_Factory implements Factory<SignInHandler> {
  private final Provider<String> cognitoClientIdProvider;

  private final Provider<String> userPoolIdProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<CognitoIdentityProviderClient> cognitoClientProvider;

  private SignInHandler_Factory(Provider<String> cognitoClientIdProvider,
      Provider<String> userPoolIdProvider, Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider) {
    this.cognitoClientIdProvider = cognitoClientIdProvider;
    this.userPoolIdProvider = userPoolIdProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.cognitoClientProvider = cognitoClientProvider;
  }

  @Override
  public SignInHandler get() {
    return newInstance(cognitoClientIdProvider.get(), userPoolIdProvider.get(), objectMapperProvider.get(), cognitoClientProvider.get());
  }

  public static SignInHandler_Factory create(Provider<String> cognitoClientIdProvider,
      Provider<String> userPoolIdProvider, Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider) {
    return new SignInHandler_Factory(cognitoClientIdProvider, userPoolIdProvider, objectMapperProvider, cognitoClientProvider);
  }

  public static SignInHandler newInstance(String cognitoClientId, String userPoolId,
      ObjectMapper objectMapper, CognitoIdentityProviderClient cognitoClient) {
    return new SignInHandler(cognitoClientId, userPoolId, objectMapper, cognitoClient);
  }
}
