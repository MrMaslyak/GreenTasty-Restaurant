package com.restaurantbackendapp.handler.Integration.util;

import io.github.cdimascio.dotenv.Dotenv;

public class EnvironmentUtil {
    /**
     * Try to get a variable from dotenv. If it's not present, try to get it from environment.
     *
     * @param dotenv Dotenv instance to get the variable from.
     * @param key    Variable's string key
     * @return String that represents variable's value
     */
    public static String getFromDotenvOrEnv(Dotenv dotenv, String key) {
        return dotenv.get(key, System.getenv(key));
    }

    /**
     * Try to get a variable from dotenv. If it's not present, try to get it from environment.
     * If it's not present, return default
     *
     * @param dotenv       Dotenv instance to get the variable from.
     * @param key          Variable's string key
     * @param defaultValue Default value to use
     * @return String that represents variable's value
     */
    public static String getFromDotenvOrEnvOrDefault(Dotenv dotenv, String key, String defaultValue) {
        var envString = getFromDotenvOrEnv(dotenv, key);
        return envString == null ? defaultValue : envString;
    }
}
