package com.restaurantbackendapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.AwsClientsModule;
import com.restaurantbackendapp.di.AwsClientsModule_ProvideCognitoIdentityProviderClientFactory;
import com.restaurantbackendapp.di.AwsClientsModule_ProvideDynamoDbClientFactory;
import com.restaurantbackendapp.di.AwsClientsModule_ProvideS3PresignerFactory;
import com.restaurantbackendapp.di.ConfigModule;
import com.restaurantbackendapp.di.ConfigModule_ProvideCognitoClientIdFactory;
import com.restaurantbackendapp.di.ConfigModule_ProvideCognitoUserPoolIdFactory;
import com.restaurantbackendapp.di.ConfigModule_ProvideS3ServiceFactory;
import com.restaurantbackendapp.di.ConfigModule_ProvideTablePrefixFactory;
import com.restaurantbackendapp.di.SerializationModule;
import com.restaurantbackendapp.di.SerializationModule_ProvideObjectMapperFactory;
import com.restaurantbackendapp.handler.CancelReservationHandler;
import com.restaurantbackendapp.handler.CreateReservationHandler;
import com.restaurantbackendapp.handler.GetAvailableTablesHandler;
import com.restaurantbackendapp.handler.GetLocationFeedbacksHandler;
import com.restaurantbackendapp.handler.GetReservationHandler;
import com.restaurantbackendapp.handler.UpdateReservationHandler;
import com.restaurantbackendapp.handler.auth.RefreshTokenHandler;
import com.restaurantbackendapp.handler.auth.SignInHandler;
import com.restaurantbackendapp.handler.auth.SignOutHandler;
import com.restaurantbackendapp.handler.auth.SignUpHandler;
import com.restaurantbackendapp.handler.dishes.GetPopularDishesHandler;
import com.restaurantbackendapp.handler.dishes.GetSpecialityDishesHandler;
import com.restaurantbackendapp.handler.locations.GetLocationOptionsHandler;
import com.restaurantbackendapp.handler.locations.GetLocationsHandler;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.router.Router;
import com.restaurantbackendapp.util.S3Service;
import dagger.internal.DaggerGenerated;
import dagger.internal.Preconditions;
import dagger.internal.SetBuilder;
import java.util.Set;
import javax.annotation.processing.Generated;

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
public final class DaggerLambdaComponent {
  private DaggerLambdaComponent() {
  }

  public static Builder builder() {
    return new Builder();
  }

  public static LambdaComponent create() {
    return new Builder().build();
  }

  public static final class Builder {
    private SerializationModule serializationModule;

    private AwsClientsModule awsClientsModule;

    private ConfigModule configModule;

    private Builder() {
    }

    public Builder serializationModule(SerializationModule serializationModule) {
      this.serializationModule = Preconditions.checkNotNull(serializationModule);
      return this;
    }

    public Builder awsClientsModule(AwsClientsModule awsClientsModule) {
      this.awsClientsModule = Preconditions.checkNotNull(awsClientsModule);
      return this;
    }

    public Builder configModule(ConfigModule configModule) {
      this.configModule = Preconditions.checkNotNull(configModule);
      return this;
    }

    public LambdaComponent build() {
      if (serializationModule == null) {
        this.serializationModule = new SerializationModule();
      }
      if (awsClientsModule == null) {
        this.awsClientsModule = new AwsClientsModule();
      }
      if (configModule == null) {
        this.configModule = new ConfigModule();
      }
      return new LambdaComponentImpl(serializationModule, awsClientsModule, configModule);
    }
  }

  private static final class LambdaComponentImpl implements LambdaComponent {
    private final ConfigModule configModule;

    private final SerializationModule serializationModule;

    private final AwsClientsModule awsClientsModule;

    private final LambdaComponentImpl lambdaComponentImpl = this;

    LambdaComponentImpl(SerializationModule serializationModuleParam,
        AwsClientsModule awsClientsModuleParam, ConfigModule configModuleParam) {
      this.configModule = configModuleParam;
      this.serializationModule = serializationModuleParam;
      this.awsClientsModule = awsClientsModuleParam;

    }

    SignInHandler signInHandler() {
      return new SignInHandler(ConfigModule_ProvideCognitoClientIdFactory.provideCognitoClientId(configModule), ConfigModule_ProvideCognitoUserPoolIdFactory.provideCognitoUserPoolId(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideCognitoIdentityProviderClientFactory.provideCognitoIdentityProviderClient(awsClientsModule));
    }

    SignUpHandler signUpHandler() {
      return new SignUpHandler(ConfigModule_ProvideCognitoClientIdFactory.provideCognitoClientId(configModule), ConfigModule_ProvideCognitoUserPoolIdFactory.provideCognitoUserPoolId(configModule), ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideCognitoIdentityProviderClientFactory.provideCognitoIdentityProviderClient(awsClientsModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule));
    }

    SignOutHandler signOutHandler() {
      return new SignOutHandler(ConfigModule_ProvideCognitoUserPoolIdFactory.provideCognitoUserPoolId(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideCognitoIdentityProviderClientFactory.provideCognitoIdentityProviderClient(awsClientsModule));
    }

    RefreshTokenHandler refreshTokenHandler() {
      return new RefreshTokenHandler(ConfigModule_ProvideCognitoClientIdFactory.provideCognitoClientId(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideCognitoIdentityProviderClientFactory.provideCognitoIdentityProviderClient(awsClientsModule));
    }

    GetLocationOptionsHandler getLocationOptionsHandler() {
      return new GetLocationOptionsHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule));
    }

    S3Service s3Service() {
      return ConfigModule_ProvideS3ServiceFactory.provideS3Service(configModule, AwsClientsModule_ProvideS3PresignerFactory.provideS3Presigner(awsClientsModule));
    }

    GetLocationsHandler getLocationsHandler() {
      return new GetLocationsHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), s3Service());
    }

    GetPopularDishesHandler getPopularDishesHandler() {
      return new GetPopularDishesHandler(SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), s3Service());
    }

    GetSpecialityDishesHandler getSpecialityDishesHandler() {
      return new GetSpecialityDishesHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), s3Service());
    }

    GetAvailableTablesHandler getAvailableTablesHandler() {
      return new GetAvailableTablesHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), s3Service());
    }

    GetLocationFeedbacksHandler getLocationFeedbacksHandler() {
      return new GetLocationFeedbacksHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), s3Service());
    }

    CancelReservationHandler cancelReservationHandler() {
      return new CancelReservationHandler(SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule));
    }

    GetReservationHandler getReservationHandler() {
      return new GetReservationHandler(SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule), ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule));
    }

    UpdateReservationHandler updateReservationHandler() {
      return new UpdateReservationHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule));
    }

    CreateReservationHandler createReservationHandler() {
      return new CreateReservationHandler(ConfigModule_ProvideTablePrefixFactory.provideTablePrefix(configModule), SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule), AwsClientsModule_ProvideDynamoDbClientFactory.provideDynamoDbClient(awsClientsModule));
    }

    Set setOfRouteHandlerBuilder() {
      SetBuilder setBuilder = SetBuilder.<RouteHandler>newSetBuilder(14);
      setBuilder.add(signInHandler());
      setBuilder.add(signUpHandler());
      setBuilder.add(signOutHandler());
      setBuilder.add(refreshTokenHandler());
      setBuilder.add(getLocationOptionsHandler());
      setBuilder.add(getLocationsHandler());
      setBuilder.add(getPopularDishesHandler());
      setBuilder.add(getSpecialityDishesHandler());
      setBuilder.add(getAvailableTablesHandler());
      setBuilder.add(getLocationFeedbacksHandler());
      setBuilder.add(cancelReservationHandler());
      setBuilder.add(getReservationHandler());
      setBuilder.add(updateReservationHandler());
      setBuilder.add(createReservationHandler());
      return setBuilder.build();
    }

    Set<RouteHandler> setOfRouteHandler() {
      return setOfRouteHandlerBuilder();
    }

    @Override
    public Router router() {
      return new Router(setOfRouteHandler());
    }

    @Override
    public ObjectMapper objectMapper() {
      return SerializationModule_ProvideObjectMapperFactory.provideObjectMapper(serializationModule);
    }
  }
}
