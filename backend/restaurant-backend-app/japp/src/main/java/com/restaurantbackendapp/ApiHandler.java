package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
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
public class ApiHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {


    public Map<String, Object> handleRequest(Map<String, Object> request, Context context) {
        String path = (String) request.get("path");
        String method = (String) request.get("httpMethod");

        context.getLogger().log("Request: " + method + " " + path);

        try {
            // ─── Auth routes ───────────────────────────────
            if ("/auth/sign-up".equals(path) && "POST".equals(method)) {
//                return signUpHandler.handle(request, context);
            }

            // ─── 404 если роут не найден ───────────────────
            return response(404, "Route not found: " + method + " " + path);

        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            return response(500, "Internal server error");
        }
    }

    private Map<String, Object> response(int statusCode, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("message", message);
        Map<String, Object> result = new HashMap<>();
        result.put("statusCode", statusCode);
        result.put("body", body);
        return result;
    }
}
