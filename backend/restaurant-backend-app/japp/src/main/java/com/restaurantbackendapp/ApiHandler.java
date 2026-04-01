package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.router.Router;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.annotations.resources.DependsOn;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.ResourceType;
import com.syndicate.deployment.model.RetentionSetting;

import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import static com.syndicate.deployment.model.environment.ValueTransformer.USER_POOL_NAME_TO_CLIENT_ID;
import static com.syndicate.deployment.model.environment.ValueTransformer.USER_POOL_NAME_TO_USER_POOL_ID;

@DependsOn(resourceType = ResourceType.COGNITO_USER_POOL, name = "${tm5-user-pool}")
@LambdaHandler(
        lambdaName = "api-handler",
        roleName = "api-handler-role",
        isPublishVersion = true,
        runtime = DeploymentRuntime.JAVA17,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "REGION", value = "${region}"),
        @EnvironmentVariable(key = "COGNITO_USER_POOL_ID", value = "${tm5-user-pool}", valueTransformer = USER_POOL_NAME_TO_USER_POOL_ID),
        @EnvironmentVariable(key = "COGNITO_CLIENT_ID", value = "${tm5-user-pool}", valueTransformer = USER_POOL_NAME_TO_CLIENT_ID),
        @EnvironmentVariable(key = "TABLE_PREFIX", value = "dev"),
        @EnvironmentVariable(key = "S3_BUCKET_IMAGE_NAME", value = "${tm5-images-bucket}"),
        @EnvironmentVariable(key = "TARGET_LAMBDA_ARN", value = "arn:aws:lambda:${region}:${account_id}:function:${reservation-status-checker}"),
        @EnvironmentVariable(key = "SCHEDULER_ROLE_ARN", value = "arn:aws:iam::${account_id}:role/${scheduler-trigger-role}"),
        @EnvironmentVariable(key = "MANAGER_EMAIL", value = "${manager_email}"),
        @EnvironmentVariable(key = "SES_SENDER_EMAIL", value = "${ses_sender_email}"),
})
public class ApiHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private final ObjectMapper objectMapper;
    private final Router router;

    public ApiHandler() {
        LambdaComponent lambdaComponent = DaggerLambdaComponent.create();
        this.router = lambdaComponent.router();
        this.objectMapper = lambdaComponent.objectMapper();
    }

    public ApiHandler(Router router, ObjectMapper objectMapper) {
        this.router = router;
        this.objectMapper = objectMapper;
    }

    /**
     * Main application entrypoint. Routes requests based on HTTP method and path.
     */
    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent request, Context context) {
        context.getLogger().log("FULL REQUEST: " + request.toString());
        String path = request.getPath();
        String method = request.getHttpMethod();

        context.getLogger().log("Request: " + method + " " + path);
        try {
            var resolvedRoute = router.resolve(method, path);

            if (resolvedRoute == null) {
                String errorMsg = "Route not found: " + method + " " + path;
                return createSimpleResponse(404, Map.of("message", errorMsg), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            // Forward request to a handler
            var handler = resolvedRoute.handler();
            return handler.handle(request, context, resolvedRoute.pathParams());
        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage() + e.getClass().getName());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}
