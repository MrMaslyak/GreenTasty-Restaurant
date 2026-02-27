package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.request.SignInRequest;
import com.restaurantbackendapp.model.response.SignInResponse;
import com.restaurantbackendapp.model.validator.SignInValidator;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SignInHandler {
    private static final CognitoIdentityProviderClient COGNITO_CLIENT = CognitoIdentityProviderClient.create();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");
    private static final String USER_POOL_ID = System.getenv("COGNITO_USER_POOL_ID");

    public SignInHandler() {}

    public Map<String, Object> handle(Map<String, Object> request, Context context) {
        try {
            String bodyString = (String) request.get("body");
            SignInRequest signInRequest = OBJECT_MAPPER.readValue(bodyString, SignInRequest.class);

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

            return createResponse(200, responseBody);

        }
        catch (IllegalArgumentException e) {
            // Validator returns descriptive error messages by design
            return createResponse(400, Map.of("message", e.getMessage()));
        } catch (NotAuthorizedException | UserNotFoundException e) {
            return createResponse(422, Map.of("message", "Invalid email or password"));
        } catch (Exception e) {
            context.getLogger().log("Sign-in error: " + e.getMessage());
            return createResponse(500, Map.of("message", "Server-side sign in error"));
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

    private Map<String, Object> createResponse(int statusCode, Object body) {
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", statusCode);
        try {
            response.put("body", OBJECT_MAPPER.writeValueAsString(body));
        } catch (Exception e) {
            response.put("body", "{\"message\": \"Internal serialization error\"}");
        }
        response.put("headers", Map.of("Content-Type", "application/json",
                "Access-Control-Allow-Origin", "*"));
        return response;
    }
}