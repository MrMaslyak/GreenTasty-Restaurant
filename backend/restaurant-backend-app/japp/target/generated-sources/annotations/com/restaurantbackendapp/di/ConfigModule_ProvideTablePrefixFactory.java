package com.restaurantbackendapp.di;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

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
public final class ConfigModule_ProvideTablePrefixFactory implements Factory<String> {
  private final ConfigModule module;

  private ConfigModule_ProvideTablePrefixFactory(ConfigModule module) {
    this.module = module;
  }

  @Override
  public String get() {
    return provideTablePrefix(module);
  }

  public static ConfigModule_ProvideTablePrefixFactory create(ConfigModule module) {
    return new ConfigModule_ProvideTablePrefixFactory(module);
  }

  public static String provideTablePrefix(ConfigModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideTablePrefix());
  }
}
