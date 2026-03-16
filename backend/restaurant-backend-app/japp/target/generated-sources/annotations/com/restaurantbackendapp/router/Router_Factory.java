package com.restaurantbackendapp.router;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import java.util.Set;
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
public final class Router_Factory implements Factory<Router> {
  private final Provider<Set<RouteHandler>> routesProvider;

  private Router_Factory(Provider<Set<RouteHandler>> routesProvider) {
    this.routesProvider = routesProvider;
  }

  @Override
  public Router get() {
    return newInstance(routesProvider.get());
  }

  public static Router_Factory create(Provider<Set<RouteHandler>> routesProvider) {
    return new Router_Factory(routesProvider);
  }

  public static Router newInstance(Set<RouteHandler> routes) {
    return new Router(routes);
  }
}
