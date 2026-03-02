package com.restaurantbackendapp;

import com.restaurantbackendapp.di.RouteHandlersModule;
import dagger.Component;

@Component(modules = {
        RouteHandlersModule.class
})
public interface LambdaComponent {
    Routes routes();
}
