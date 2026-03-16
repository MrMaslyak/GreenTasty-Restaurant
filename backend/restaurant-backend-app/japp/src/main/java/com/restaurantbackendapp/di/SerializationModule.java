package com.restaurantbackendapp.di;

import com.fasterxml.jackson.databind.ObjectMapper;
import dagger.Module;
import dagger.Provides;

@Module
public class SerializationModule {
    @Provides
    ObjectMapper provideObjectMapper() {
        return new ObjectMapper();
    }
}
