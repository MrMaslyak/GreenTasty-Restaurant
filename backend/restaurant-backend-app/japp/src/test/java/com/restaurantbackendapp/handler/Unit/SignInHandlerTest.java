package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.auth.SignInHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class SignInHandlerTest {

    @Mock
    private CognitoIdentityProviderClient cognito;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private SignInHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);

        String testCognitoClientId = "test-client-id";
        String testUserPoolId = "test-pool-id";
        ObjectMapper objectMapper = new ObjectMapper();

        handler = new SignInHandler(testCognitoClientId, testUserPoolId, objectMapper, cognito);
    }

    private APIGatewayProxyRequestEvent buildRequest(String email, String password) {
        var body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        return new APIGatewayProxyRequestEvent().withBody(body);
    }

    private void mockSuccessfulAuth(String role) {
        AuthenticationResultType authResult = AuthenticationResultType.builder()
                .idToken("test-id-token")
                .accessToken("test-access-token")
                .refreshToken("test-refresh-token")
                .build();

        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenReturn(InitiateAuthResponse.builder()
                        .authenticationResult(authResult)
                        .build());

        when(cognito.adminGetUser(any(AdminGetUserRequest.class)))
                .thenReturn(AdminGetUserResponse.builder()
                        .userAttributes(
                                AttributeType.builder().name("given_name").value("John").build(),
                                AttributeType.builder().name("family_name").value("Smith").build()
                        )
                        .build());

        when(cognito.adminListGroupsForUser(any(AdminListGroupsForUserRequest.class)))
                .thenReturn(AdminListGroupsForUserResponse.builder()
                        .groups(GroupType.builder().groupName(role).build())
                        .build());
    }

    // ===== SUCCESS =====

    @Test
    void shouldReturn200WhenValidCustomerCredentials() {
        mockSuccessfulAuth("CUSTOMER");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("john@example.com", "Test123!"), context, null);

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldReturn200WhenValidWaiterCredentials() {
        mockSuccessfulAuth("WAITER");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("waiter@example.com", "Test123!"), context, null);

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldReturn200WhenValidAdminCredentials() {
        mockSuccessfulAuth("ADMIN");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("admin@example.com", "Test123!"), context, null);

        assertEquals(200, response.getStatusCode());
    }

    // ===== VALIDATION 400 =====

    @Test
    void shouldReturn400WhenEmailIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("", "Test123!"), context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("john@example.com", ""), context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenEmailIsInvalid() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("not-an-email", "Test123!"), context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenBodyIsNull() {
        var request = new APIGatewayProxyRequestEvent().withBody(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenUnknownFieldProvided() {
        var request = new APIGatewayProxyRequestEvent().withBody(
                "{\"email\":\"john@example.com\",\"password\":\"Test123!\",\"unknownField\":\"oops\"}"
        );

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
    }

    // ===== INVALID CREDENTIALS 422 =====

    @Test
    void shouldReturn422WhenPasswordIsWrong() {
        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(NotAuthorizedException.builder()
                        .message("Incorrect username or password").build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("john@example.com", "WrongPass999!"), context, null);

        assertEquals(422, response.getStatusCode());
    }

    @Test
    void shouldReturn404WhenUserDoesNotExist() {
        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(UserNotFoundException.builder()
                        .message("User does not exist").build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("nonexistent@example.com", "Test123!"), context, null);

        assertEquals(404, response.getStatusCode());
    }

    // ===== SERVER ERROR 500 =====

    @Test
    void shouldReturn500WhenCognitoFails() {
        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(new RuntimeException("Cognito connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("john@example.com", "Test123!"), context, null);

        assertEquals(500, response.getStatusCode());
    }
}