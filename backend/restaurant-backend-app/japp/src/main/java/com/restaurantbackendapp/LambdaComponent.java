package com.restaurantbackendapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.*;
import com.restaurantbackendapp.router.Router;
import dagger.Component;

@Component(modules = {
        SerializationModule.class,
        RouteHandlersModule.class,
        AwsClientsModule.class,
        ConfigModule.class,
        RepositoriesModule.class,
        ServicesModule.class
})
public interface LambdaComponent {
    Router router();

    ObjectMapper objectMapper();
}
