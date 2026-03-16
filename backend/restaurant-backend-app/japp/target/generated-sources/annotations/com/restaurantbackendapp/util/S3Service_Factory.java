package com.restaurantbackendapp.util;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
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
public final class S3Service_Factory implements Factory<S3Service> {
  private final Provider<S3Presigner> presignerProvider;

  private final Provider<String> bucketNameProvider;

  private S3Service_Factory(Provider<S3Presigner> presignerProvider,
      Provider<String> bucketNameProvider) {
    this.presignerProvider = presignerProvider;
    this.bucketNameProvider = bucketNameProvider;
  }

  @Override
  public S3Service get() {
    return newInstance(presignerProvider.get(), bucketNameProvider.get());
  }

  public static S3Service_Factory create(Provider<S3Presigner> presignerProvider,
      Provider<String> bucketNameProvider) {
    return new S3Service_Factory(presignerProvider, bucketNameProvider);
  }

  public static S3Service newInstance(S3Presigner presigner, String bucketName) {
    return new S3Service(presigner, bucketName);
  }
}
