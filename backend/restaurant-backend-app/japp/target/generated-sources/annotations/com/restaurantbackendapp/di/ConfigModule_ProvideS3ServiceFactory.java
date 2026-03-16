package com.restaurantbackendapp.di;

import com.restaurantbackendapp.util.S3Service;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.Provider;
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
public final class ConfigModule_ProvideS3ServiceFactory implements Factory<S3Service> {
  private final ConfigModule module;

  private final Provider<S3Presigner> presignerProvider;

  private ConfigModule_ProvideS3ServiceFactory(ConfigModule module,
      Provider<S3Presigner> presignerProvider) {
    this.module = module;
    this.presignerProvider = presignerProvider;
  }

  @Override
  public S3Service get() {
    return provideS3Service(module, presignerProvider.get());
  }

  public static ConfigModule_ProvideS3ServiceFactory create(ConfigModule module,
      Provider<S3Presigner> presignerProvider) {
    return new ConfigModule_ProvideS3ServiceFactory(module, presignerProvider);
  }

  public static S3Service provideS3Service(ConfigModule instance, S3Presigner presigner) {
    return Preconditions.checkNotNullFromProvides(instance.provideS3Service(presigner));
  }
}
