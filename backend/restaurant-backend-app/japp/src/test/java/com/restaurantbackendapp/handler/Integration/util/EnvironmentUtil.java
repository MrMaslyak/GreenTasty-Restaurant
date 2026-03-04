package com.restaurantbackendapp.handler.Integration.util;

import io.github.cdimascio.dotenv.Dotenv;

public class EnvironmentUtil {
    public static String getFromDotenvOrEnv(Dotenv dotenv, String key) {
        return dotenv.get(key, System.getenv(key));
    }
}
