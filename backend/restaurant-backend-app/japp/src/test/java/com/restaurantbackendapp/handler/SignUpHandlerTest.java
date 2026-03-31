package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.auth.SignUpHandler;
import com.restaurantbackendapp.model.request.SignUpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminAddUserToGroupRequest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class SignUpHandlerTest {

    @Mock
    private CognitoIdentityProviderClient cognito;

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private SignUpHandler handler;

    private static final String TEST_EMAIL_CUSTOMER = "doNotTakeThisEmailForCustomer@example.com";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);

        String testClientId = "test-client-id";
        String testPoolId = "test-pool-id";
        String testTablePrefix = "dev";
        ObjectMapper objectMapper = new ObjectMapper();

        handler = new SignUpHandler(testClientId, testPoolId, testTablePrefix, objectMapper, cognito, dynamoDB);
    }

    private APIGatewayProxyRequestEvent buildRequest(String firstName, String lastName,
                                                     String email, String password) {
        var body = String.format(
                "{\"firstName\":\"%s\",\"lastName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
                firstName, lastName, email, password
        );
        return new APIGatewayProxyRequestEvent().withBody(body);
    }

    // ===== SUCCESS =====

    @Test
    void shouldReturn201WhenValidRequest() {
        // Mock DynamoDB - user does not exist
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build())  // isExist check
                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build()); // StaffEmailList check

        // Mock Cognito
        when(cognito.signUp(any(software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest.class)))
                .thenReturn(SignUpResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );

        assertEquals(201, response.getStatusCode());
    }

    // ===== VALIDATION 400 =====

    @Test
    void shouldReturn400WhenFirstNameIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("", "Smith", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenLastNameIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenEmailIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", "", "Test123!"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenEmailIsInvalid() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", "invalid-email", "Test123!"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, ""),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordTooShort() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "T1!a"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordNoUppercase() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "test123!@#"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordNoLowercase() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "TEST123!@#"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordNoDigit() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "TestABC!@#"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenPasswordNoSpecialChar() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "TestABC123"),
                context, null
        );
        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenUnknownFieldProvided() {
        var request = new APIGatewayProxyRequestEvent().withBody(
                "{\"firstName\":\"John\",\"lastName\":\"Smith\",\"email\":\"" + TEST_EMAIL_CUSTOMER + "\",\"password\":\"Test123!\",\"unknownField\":\"oops\"}"
        );

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
    }

    // ===== EMAIL EXISTS 409 =====

    @Test
    void shouldReturn409WhenEmailAlreadyExistsInDynamoDB() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().count(1).build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "Test123!@#"),
                context, null
        );
        assertEquals(409, response.getStatusCode());
    }

    @Test
    void shouldReturn409WhenCognitoThrowsUsernameExistsException() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build());

        when(cognito.signUp(any(software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest.class)))
                .thenThrow(UsernameExistsException.builder().message("Email address already exists").build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );
        assertEquals(409, response.getStatusCode());
    }

    @Test
    void shouldReturnPostMethod() {
        assertEquals("POST", handler.method());
    }

    @Test
    void shouldReturnSignUpPath() {
        assertEquals("/auth/sign-up", handler.path());
    }

    @Test
    @DisplayName("Should assign ADMIN role when email is in staff list with ADMIN role")
    void shouldAssignAdminRoleWhenEmailInStaffList() {
        // 1. isExist check (returns 0)
        // 2. StaffEmailList check (returns 1 with role ADMIN)
        Map<String, AttributeValue> staffItem = Map.of(
                "email", AttributeValue.builder().s(TEST_EMAIL_CUSTOMER).build(),
                "role", AttributeValue.builder().s("ADMIN").build()
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build())
                .thenReturn(ScanResponse.builder().count(1).items(List.of(staffItem)).build());

        // Mock Cognito calls
        when(cognito.signUp(any(software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest.class)))
                .thenReturn(SignUpResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Staff", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );

        assertEquals(201, response.getStatusCode());

        verify(dynamoDB).putItem(argThat((PutItemRequest putRequest) ->
                putRequest.item().get("role").s().equals("ADMIN")
        ));
    }

    @Test
    @DisplayName("Should log error and default to WAITER when staff role string is invalid")
    void shouldFallbackToWaiterAndLogErrorWhenRoleIsInvalid() {
        // 1. Arrange: Staff found with an invalid role string
        String invalidRole = "SUPER_ADMIN_99";
        Map<String, AttributeValue> staffItem = Map.of(
                "email", AttributeValue.builder().s(TEST_EMAIL_CUSTOMER).build(),
                "role", AttributeValue.builder().s(invalidRole).build()
        );

        // Mock first scan (isExist check) -> 0
        // Mock second scan (staff check) -> 1 item with invalid role
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build())
                .thenReturn(ScanResponse.builder().count(1).items(List.of(staffItem)).build());

        // Mock Cognito success
        when(cognito.signUp(any(software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest.class)))
                .thenReturn(SignUpResponse.builder().build());

        // 2. Act
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Staff", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );

        // 3. Assert
        assertEquals(201, response.getStatusCode());

        // Verify the catch block logic: Error was logged with the specific message
        String expectedErrorPart = "failed to parse UserRole from string literal: \"SUPER_ADMIN_99\"";
        verify(logger).log(argThat((String msg) -> msg.contains(expectedErrorPart)));

        // Verify the fallback: user was saved to DynamoDB with WAITER role
        verify(dynamoDB).putItem(argThat((PutItemRequest req) ->
                req.item().get("role").s().equals("WAITER")
        ));

        // Verify Cognito group assignment also used the fallback WAITER role
        verify(cognito).adminAddUserToGroup(argThat((AdminAddUserToGroupRequest groupReq) ->
                groupReq.groupName().equals("WAITER")
        ));
    }
}
