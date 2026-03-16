package com.restaurantbackendapp.handler.locations;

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
public final class GetLocationsHandler_Factory implements Factory<GetLocationsHandler> {
  private final Provider<String> tablePrefixProvider;

  private final Provider<ObjectMapper> objectMapperProvider;

  private final Provider<DynamoDbClient> dynamoDBProvider;

  private final Provider<S3Service> s3ServiceProvider;

  private GetLocationsHandler_Factory(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider,
      Provider<S3Service> s3ServiceProvider) {
    this.tablePrefixProvider = tablePrefixProvider;
    this.objectMapperProvider = objectMapperProvider;
    this.dynamoDBProvider = dynamoDBProvider;
    this.s3ServiceProvider = s3ServiceProvider;
  }

  @Override
  public GetLocationsHandler get() {
    return newInstance(tablePrefixProvider.get(), objectMapperProvider.get(), dynamoDBProvider.get(), s3ServiceProvider.get());
  }

  public static GetLocationsHandler_Factory create(Provider<String> tablePrefixProvider,
      Provider<ObjectMapper> objectMapperProvider, Provider<DynamoDbClient> dynamoDBProvider,
      Provider<S3Service> s3ServiceProvider) {
    return new GetLocationsHandler_Factory(tablePrefixProvider, objectMapperProvider, dynamoDBProvider, s3ServiceProvider);
  }

  public static GetLocationsHandler newInstance(String tablePrefix, ObjectMapper objectMapper,
      DynamoDbClient dynamoDB, S3Service s3Service) {
    return new GetLocationsHandler(tablePrefix, objectMapper, dynamoDB, s3Service);
  }
}
