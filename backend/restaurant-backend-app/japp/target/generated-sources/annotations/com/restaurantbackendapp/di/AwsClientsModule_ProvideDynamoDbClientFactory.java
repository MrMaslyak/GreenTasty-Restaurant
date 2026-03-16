package com.restaurantbackendapp.di;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@ScopeMetadata
@QualifierMetadata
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
public final class AwsClientsModule_ProvideDynamoDbClientFactory implements Factory<DynamoDbClient> {
  private final AwsClientsModule module;

  private AwsClientsModule_ProvideDynamoDbClientFactory(AwsClientsModule module) {
    this.module = module;
  }

  @Override
  public DynamoDbClient get() {
    return provideDynamoDbClient(module);
  }

  public static AwsClientsModule_ProvideDynamoDbClientFactory create(AwsClientsModule module) {
    return new AwsClientsModule_ProvideDynamoDbClientFactory(module);
  }

  public static DynamoDbClient provideDynamoDbClient(AwsClientsModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideDynamoDbClient());
  }
}
