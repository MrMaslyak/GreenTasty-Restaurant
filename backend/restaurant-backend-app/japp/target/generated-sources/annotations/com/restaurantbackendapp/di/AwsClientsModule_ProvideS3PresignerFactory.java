package com.restaurantbackendapp.di;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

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
public final class AwsClientsModule_ProvideS3PresignerFactory implements Factory<S3Presigner> {
  private final AwsClientsModule module;

  private AwsClientsModule_ProvideS3PresignerFactory(AwsClientsModule module) {
    this.module = module;
  }

  @Override
  public S3Presigner get() {
    return provideS3Presigner(module);
  }

  public static AwsClientsModule_ProvideS3PresignerFactory create(AwsClientsModule module) {
    return new AwsClientsModule_ProvideS3PresignerFactory(module);
  }

  public static S3Presigner provideS3Presigner(AwsClientsModule instance) {
    return Preconditions.checkNotNullFromProvides(instance.provideS3Presigner());
  }
}
