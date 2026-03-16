package com.restaurantbackendapp.handler.dishes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.util.S3Service;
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
public final class GetPopularDishesHandler_Factory implements Factory<GetPopularDishesHandler> {
  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private final Provider<String> tablePrefixProvider;

  private final Provider<S3Service> s3ServiceProvider;

  private GetPopularDishesHandler_Factory(Provider<ObjectMapper> objectMapperProvider,
      Provider<DynamoDbClient> dynamoDBProvider, Provider<String> tablePrefixProvider,
      Provider<S3Service> s3ServiceProvider) {
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
    this.tablePrefixProvider = tablePrefixProvider;
    this.s3ServiceProvider = s3ServiceProvider;
  }

  @Override
  public GetPopularDishesHandler get() {
    return newInstance(objectMapperProvider.get(), dynamoDBProvider.get(), tablePrefixProvider.get(), s3ServiceProvider.get());
  }

  public static GetPopularDishesHandler_Factory create(Provider<ObjectMapper> objectMapperProvider,
      Provider<DynamoDbClient> dynamoDBProvider, Provider<String> tablePrefixProvider,
      Provider<S3Service> s3ServiceProvider) {
    return new GetPopularDishesHandler_Factory(objectMapperProvider, dynamoDBProvider, tablePrefixProvider, s3ServiceProvider);
  }

  public static GetPopularDishesHandler newInstance(ObjectMapper objectMapper,
      DynamoDbClient dynamoDB, String tablePrefix, S3Service s3Service) {
    return new GetPopularDishesHandler(objectMapper, dynamoDB, tablePrefix, s3Service);
  }
}
