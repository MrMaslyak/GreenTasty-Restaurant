package com.restaurantbackendapp.di;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
@QualifierMetadata("com.restaurantbackendapp.di.annotation.UserPoolId")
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
public final class ConfigModule_ProvideCognitoUserPoolIdFactory implements Factory<String> {
  private final ConfigModule module;

  private ConfigModule_ProvideCognitoUserPoolIdFactory(ConfigModule module) {
    this.module = module;
  }

  @Override
  public String get() {
    return provideCognitoUserPoolId(module);
  }

  public static ConfigModule_ProvideCognitoUserPoolIdFactory create(ConfigModule module) {
    return new ConfigModule_ProvideCognitoUserPoolIdFactory(module);
  }

  public static String provideCognitoUserPoolId(ConfigModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideCognitoUserPoolId());
  }
}
