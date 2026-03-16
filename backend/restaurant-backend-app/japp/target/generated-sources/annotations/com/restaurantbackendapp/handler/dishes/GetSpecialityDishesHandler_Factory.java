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
public final class GetSpecialityDishesHandler_Factory implements Factory<GetSpecialityDishesHandler> {
  private final Provider<String> tablePrefixProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private final Provider<S3Service> s3ServiceProvider;

  private GetSpecialityDishesHandler_Factory(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider,
      Provider<S3Service> s3ServiceProvider) {
    this.tablePrefixProvider = tablePrefixProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
    this.s3ServiceProvider = s3ServiceProvider;
  }

  @Override
  public GetSpecialityDishesHandler get() {
    return newInstance(tablePrefixProvider.get(), objectMapperProvider.get(), dynamoDBProvider.get(), s3ServiceProvider.get());
  }

  public static GetSpecialityDishesHandler_Factory create(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider,
      Provider<S3Service> s3ServiceProvider) {
    return new GetSpecialityDishesHandler_Factory(tablePrefixProvider, objectMapperProvider, dynamoDBProvider, s3ServiceProvider);
  }

  public static GetSpecialityDishesHandler newInstance(String tablePrefix,
      ObjectMapper objectMapper, DynamoDbClient dynamoDB, S3Service s3Service) {
    return new GetSpecialityDishesHandler(tablePrefix, objectMapper, dynamoDB, s3Service);
  }
}
