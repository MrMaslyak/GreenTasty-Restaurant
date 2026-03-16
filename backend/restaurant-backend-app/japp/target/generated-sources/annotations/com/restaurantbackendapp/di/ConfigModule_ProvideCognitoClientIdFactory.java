package com.restaurantbackendapp.di;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
@QualifierMetadata("com.restaurantbackendapp.di.annotation.CognitoClientId")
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
public final class ConfigModule_ProvideCognitoClientIdFactory implements Factory<String> {
  private final ConfigModule module;

  private ConfigModule_ProvideCognitoClientIdFactory(ConfigModule module) {
    this.module = module;
  }

  @Override
  public String get() {
    return provideCognitoClientId(module);
  }

  public static ConfigModule_ProvideCognitoClientIdFactory create(ConfigModule module) {
    return new ConfigModule_ProvideCognitoClientIdFactory(module);
  }

  public static String provideCognitoClientId(ConfigModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideCognitoClientId());
  }
}
