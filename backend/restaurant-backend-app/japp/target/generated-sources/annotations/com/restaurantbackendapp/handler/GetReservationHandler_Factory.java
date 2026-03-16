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
public final class GetReservationHandler_Factory implements Factory<GetReservationHandler> {
  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private final Provider<String> tablePrefixProvider;

  private GetReservationHandler_Factory(Provider<ObjectMapper> objectMapperProvider,
      Provider<DynamoDbClient> dynamoDBProvider, Provider<String> tablePrefixProvider) {
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
    this.tablePrefixProvider = tablePrefixProvider;
  }

  @Override
  public GetReservationHandler get() {
    return newInstance(objectMapperProvider.get(), dynamoDBProvider.get(), tablePrefixProvider.get());
  }

  public static GetReservationHandler_Factory create(Provider<ObjectMapper> objectMapperProvider,
      Provider<DynamoDbClient> dynamoDBProvider, Provider<String> tablePrefixProvider) {
    return new GetReservationHandler_Factory(objectMapperProvider, dynamoDBProvider, tablePrefixProvider);
  }

  public static GetReservationHandler newInstance(ObjectMapper objectMapper,
      DynamoDbClient dynamoDB, String tablePrefix) {
    return new GetReservationHandler(objectMapper, dynamoDB, tablePrefix);
  }
}
