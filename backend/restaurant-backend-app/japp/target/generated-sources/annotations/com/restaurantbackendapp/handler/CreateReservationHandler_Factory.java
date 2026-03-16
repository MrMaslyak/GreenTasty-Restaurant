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
public final class CreateReservationHandler_Factory implements Factory<CreateReservationHandler> {
  private final Provider<String> tablePrefixProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private CreateReservationHandler_Factory(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider) {
    this.tablePrefixProvider = tablePrefixProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
  }

  @Override
  public CreateReservationHandler get() {
    return newInstance(tablePrefixProvider.get(), objectMapperProvider.get(), dynamoDBProvider.get());
  }

  public static CreateReservationHandler_Factory create(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider) {
    return new CreateReservationHandler_Factory(tablePrefixProvider, objectMapperProvider, dynamoDBProvider);
  }

  public static CreateReservationHandler newInstance(String tablePrefix, ObjectMapper objectMapper,
      DynamoDbClient dynamoDB) {
    return new CreateReservationHandler(tablePrefix, objectMapper, dynamoDB);
  }
}
