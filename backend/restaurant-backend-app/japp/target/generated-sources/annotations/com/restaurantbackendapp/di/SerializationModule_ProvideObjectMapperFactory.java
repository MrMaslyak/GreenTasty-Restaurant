package com.restaurantbackendapp.di;

import com.fasterxml.jackson.databind.ObjectMapper;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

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
public final class SerializationModule_ProvideObjectMapperFactory implements Factory<ObjectMapper> {
  private final SerializationModule module;

  private SerializationModule_ProvideObjectMapperFactory(SerializationModule module) {
    this.module = module;
  }

  @Override
  public ObjectMapper get() {
    return provideObjectMapper(module);
  }

  public static SerializationModule_ProvideObjectMapperFactory create(SerializationModule module) {
    return new SerializationModule_ProvideObjectMapperFactory(module);
  }

  public static ObjectMapper provideObjectMapper(SerializationModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideObjectMapper());
  }
}
