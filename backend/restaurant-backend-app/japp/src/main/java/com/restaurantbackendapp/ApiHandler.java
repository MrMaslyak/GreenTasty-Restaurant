package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.restaurantbackendapp.handler.RefreshTokenHandler;
import com.restaurantbackendapp.handler.SignOutHandler;
import com.restaurantbackendapp.handler.SignUpHandler;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.restaurantbackendapp.handler.SignInHandler;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;

import java.util.HashMap;
import java.util.Map;

@LambdaHandler(
    lambdaName = "api-handler",
	roleName = "api-handler-role",
	isPublishVersion = true,
        runtime = DeploymentRuntime.JAVA17,
	aliasName = "${lambdas_alias_name}",
	logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "COGNITO_USER_POOL_ID", value = "eu-north-1_sKwUaDgX0"),
        @EnvironmentVariable(key = "COGNITO_CLIENT_ID", value = "6dq3nubjddrj6qlupnvitm9cue"),
        @EnvironmentVariable(key = "TABLE_PREFIX", value = "dev")
})
public class ApiHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    private final SignUpHandler signUpHandler = new SignUpHandler();
    private final SignInHandler signInHandler = new SignInHandler();
    private final RefreshTokenHandler refreshHandler = new RefreshTokenHandler();
    private final SignOutHandler signOutHandler = new SignOutHandler();

    public Map<String, Object> handleRequest(Map<String, Object> request, Context context) {
        context.getLogger().log("FULL REQUEST: " + request.toString());
        String path = (String) request.get("path");
        String method = (String) request.get("httpMethod");

        context.getLogger().log("Request: " + method + " " + path);
        context.getLogger().log("Request: " + method + " " + path);
        try {
            // ─── Auth routes ───────────────────────────────
            if ("/auth/sign-up".equals(path) && "POST".equals(method)) {
               return signUpHandler.handle(request, context);
            } else if ("/auth/sign-in".equals(path) && "POST".equals(method)) {
                return signInHandler.handle(request, context);
            } else if ("/auth/sign-out".equals(path) && "POST".equals(method)) {
                return signOutHandler.handle(request, context);
            } else if ("/auth/refresh".equals(path) && "POST".equals(method)) {
                return refreshHandler.handle(request, context);
            }

            // ─── 404 если роут не найден ───────────────────
            return response(404, "Route not found: " + method + " " + path);

        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            return response(500, "Internal server error");
        }
    }

    private Map<String, Object> response(int statusCode, String message) {
        String bodyJson = "{\"message\": \"" + message + "\"}";

        Map<String, Object> result = new HashMap<>();
        result.put("statusCode", statusCode);
        result.put("body", bodyJson);
        result.put("headers", Map.of(
                "Content-Type", "application/json",
                "Access-Control-Allow-Origin", "*"
        ));
        return result;
    }
}
