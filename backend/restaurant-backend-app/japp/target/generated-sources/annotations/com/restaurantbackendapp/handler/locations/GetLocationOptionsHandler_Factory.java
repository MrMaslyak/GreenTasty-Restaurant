package com.restaurantbackendapp.handler.locations;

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
public final class GetLocationOptionsHandler_Factory implements Factory<GetLocationOptionsHandler> {
  private final Provider<String> tablePrefixProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private GetLocationOptionsHandler_Factory(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider) {
    this.tablePrefixProvider = tablePrefixProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
  }

  @Override
  public GetLocationOptionsHandler get() {
    return newInstance(tablePrefixProvider.get(), objectMapperProvider.get(), dynamoDBProvider.get());
  }

  public static GetLocationOptionsHandler_Factory create(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider) {
    return new GetLocationOptionsHandler_Factory(tablePrefixProvider, objectMapperProvider, dynamoDBProvider);
  }

  public static GetLocationOptionsHandler newInstance(String tablePrefix, ObjectMapper objectMapper,
      DynamoDbClient dynamoDB) {
    return new GetLocationOptionsHandler(tablePrefix, objectMapper, dynamoDB);
  }
}
