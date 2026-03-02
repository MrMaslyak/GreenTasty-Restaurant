package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.request.SignInRequest;
import com.restaurantbackendapp.model.response.SignInResponse;
import com.restaurantbackendapp.model.validator.SignInValidator;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.Helper.ResponseHelper.createSimpleResponse;

public class SignInHandler implements RouteHandler {
    private static final CognitoIdentityProviderClient COGNITO_CLIENT = CognitoIdentityProviderClient.create();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");
    private static final String USER_POOL_ID = System.getenv("COGNITO_USER_POOL_ID");

    // Initial header setup for CORS
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public SignInHandler() {
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/auth/sign-in";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            SignInRequest signInRequest = OBJECT_MAPPER.readValue(request.getBody(), SignInRequest.class);

            SignInValidator.validate(signInRequest);

            var authResponse = COGNITO_CLIENT.initiateAuth(InitiateAuthRequest.builder()
                    .authFlow(AuthFlowType.USER_PASSWORD_AUTH)
                    .clientId(CLIENT_ID)
                    .authParameters(Map.of(
                            "USERNAME", signInRequest.getEmail(),
                            "PASSWORD", signInRequest.getPassword()
                    ))
                    .build());

            var authResult = authResponse.authenticationResult();

            var userResponse = COGNITO_CLIENT.adminGetUser(AdminGetUserRequest.builder()
                    .userPoolId(USER_POOL_ID)
                    .username(signInRequest.getEmail())
                    .build());

            String firstName = getAttributeValue(userResponse.userAttributes(), "given_name");
            String lastName = getAttributeValue(userResponse.userAttributes(), "family_name");

            var groupsResponse = COGNITO_CLIENT.adminListGroupsForUser(AdminListGroupsForUserRequest.builder()
                    .userPoolId(USER_POOL_ID)
                    .username(signInRequest.getEmail())
                    .build());

            String role = groupsResponse.groups().stream()
                    .map(GroupType::groupName)
                    .findFirst()
                    .orElse("CUSTOMER");

            SignInResponse responseBody = new SignInResponse(
                    authResult.idToken(),
                    authResult.accessToken(),
                    authResult.refreshToken(),
                    (firstName + " " + lastName).trim(),
                    role
            );

            return createSimpleResponse(200, responseBody, OBJECT_MAPPER, HEADERS);
        } catch (IllegalArgumentException e) {
            // Validator returns descriptive error messages by design
            return createSimpleResponse(400, Map.of("message", e.getMessage()), OBJECT_MAPPER, HEADERS);
        } catch (UserNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", "User not found"), OBJECT_MAPPER, HEADERS);
        } catch (NotAuthorizedException e) {
            return createSimpleResponse(422, Map.of("message", "User not authorized"), OBJECT_MAPPER, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("Sign-in error: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Server-side sign in error"), OBJECT_MAPPER, HEADERS);
        }
    }

    private static String getAttributeValue(List<AttributeType> attrs, String name) {
        return attrs == null ? "" :
                attrs.stream()
                        .filter(a -> name.equals(a.name()))
                        .map(AttributeType::value)
                        .findFirst()
                        .orElse("");
    }

}