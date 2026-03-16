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
@QualifierMetadata("com.restaurantbackendapp.di.annotation.UserPoolId")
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
public final class SignOutHandler_Factory implements Factory<SignOutHandler> {
  private final Provider<String> userPoolIdProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<CognitoIdentityProviderClient> cognitoClientProvider;

  private SignOutHandler_Factory(Provider<String> userPoolIdProvider,
      Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider) {
    this.userPoolIdProvider = userPoolIdProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.cognitoClientProvider = cognitoClientProvider;
  }

  @Override
  public SignOutHandler get() {
    return newInstance(userPoolIdProvider.get(), objectMapperProvider.get(), cognitoClientProvider.get());
  }

  public static SignOutHandler_Factory create(Provider<String> userPoolIdProvider,
      Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider) {
    return new SignOutHandler_Factory(userPoolIdProvider, objectMapperProvider, cognitoClientProvider);
  }

  public static SignOutHandler newInstance(String userPoolId, ObjectMapper objectMapper,
      CognitoIdentityProviderClient cognitoClient) {
    return new SignOutHandler(userPoolId, objectMapper, cognitoClient);
  }
}
