package com.restaurantbackendapp.di;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;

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
public final class AwsClientsModule_ProvideCognitoIdentityProviderClientFactory implements Factory<CognitoIdentityProviderClient> {
  private final AwsClientsModule module;

  private AwsClientsModule_ProvideCognitoIdentityProviderClientFactory(AwsClientsModule module) {
    this.module = module;
  }

  @Override
  public CognitoIdentityProviderClient get() {
    return provideCognitoIdentityProviderClient(module);
  }

  public static AwsClientsModule_ProvideCognitoIdentityProviderClientFactory create(
      AwsClientsModule module) {
    return new AwsClientsModule_ProvideCognitoIdentityProviderClientFactory(module);
  }

  public static CognitoIdentityProviderClient provideCognitoIdentityProviderClient(
      AwsClientsModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideCognitoIdentityProviderClient());
  }
}
