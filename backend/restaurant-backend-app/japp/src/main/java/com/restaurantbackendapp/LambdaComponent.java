package com.restaurantbackendapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.AwsClientsModule;
import com.restaurantbackendapp.di.ConfigModule;
import com.restaurantbackendapp.di.RouteHandlersModule;
import com.restaurantbackendapp.di.SerializationModule;
import com.restaurantbackendapp.router.Router;
import dagger.Component;

@Component(modules = {
        SerializationModule.class,
        RouteHandlersModule.class,
        AwsClientsModule.class,
        ConfigModule.class
})
public interface LambdaComponent {
    Router router();
    ObjectMapper objectMapper();
}
