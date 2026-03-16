package com.restaurantbackendapp.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@ScopeMetadata
@QualifierMetadata("com.restaurantbackendapp.di.annotation.TablePrefix")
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
public final class CancelReservationHandler_Factory implements Factory<CancelReservationHandler> {
  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private final Provider<String> tablePrefixProvider;

  private CancelReservationHandler_Factory(Provider<ObjectMapper> objectMapperProvider,
      Provider<DynamoDbClient> dynamoDBProvider, Provider<String> tablePrefixProvider) {
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
    this.tablePrefixProvider = tablePrefixProvider;
  }

  @Override
  public CancelReservationHandler get() {
    return newInstance(objectMapperProvider.get(), dynamoDBProvider.get(), tablePrefixProvider.get());
  }

  public static CancelReservationHandler_Factory create(Provider<ObjectMapper> objectMapperProvider,
      Provider<DynamoDbClient> dynamoDBProvider, Provider<String> tablePrefixProvider) {
    return new CancelReservationHandler_Factory(objectMapperProvider, dynamoDBProvider, tablePrefixProvider);
  }

  public static CancelReservationHandler newInstance(ObjectMapper objectMapper,
      DynamoDbClient dynamoDB, String tablePrefix) {
    return new CancelReservationHandler(objectMapper, dynamoDB, tablePrefix);
  }
}
