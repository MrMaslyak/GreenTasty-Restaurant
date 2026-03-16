package com.restaurantbackendapp.handler.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@ScopeMetadata
@QualifierMetadata({
    "com.restaurantbackendapp.di.annotation.CognitoClientId",
    "com.restaurantbackendapp.di.annotation.UserPoolId",
    "com.restaurantbackendapp.di.annotation.TablePrefix"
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
public final class SignUpHandler_Factory implements Factory<SignUpHandler> {
  private final Provider<String> clientIdProvider;

  private final Provider<String> userPoolIdProvider;

  private final Provider<String> tablePrefixProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<CognitoIdentityProviderClient> cognitoClientProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private SignUpHandler_Factory(Provider<String> clientIdProvider,
      Provider<String> userPoolIdProvider, Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider,
      Provider<DynamoDbClient> dynamoDBProvider) {
    this.clientIdProvider = clientIdProvider;
    this.userPoolIdProvider = userPoolIdProvider;
    this.tablePrefixProvider = tablePrefixProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.cognitoClientProvider = cognitoClientProvider;
    this.dynamoDBProvider = dynamoDBProvider;
  }

  @Override
  public SignUpHandler get() {
    return newInstance(clientIdProvider.get(), userPoolIdProvider.get(), tablePrefixProvider.get(), objectMapperProvider.get(), cognitoClientProvider.get(), dynamoDBProvider.get());
  }

  public static SignUpHandler_Factory create(Provider<String> clientIdProvider,
      Provider<String> userPoolIdProvider, Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider,
      Provider<CognitoIdentityProviderClient> cognitoClientProvider,
      Provider<DynamoDbClient> dynamoDBProvider) {
    return new SignUpHandler_Factory(clientIdProvider, userPoolIdProvider, tablePrefixProvider, objectMapperProvider, cognitoClientProvider, dynamoDBProvider);
  }

  public static SignUpHandler newInstance(String clientId, String userPoolId, String tablePrefix,
      ObjectMapper objectMapper, CognitoIdentityProviderClient cognitoClient,
      DynamoDbClient dynamoDB) {
    return new SignUpHandler(clientId, userPoolId, tablePrefix, objectMapper, cognitoClient, dynamoDB);
  }
}
