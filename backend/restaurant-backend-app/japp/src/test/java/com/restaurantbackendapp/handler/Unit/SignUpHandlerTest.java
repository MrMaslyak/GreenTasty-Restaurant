package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.auth.SignUpHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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
        when(context.getLogger()).thenReturn(logger);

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

    // ===== SERVER ERROR 500 =====

    @Test
    void shouldReturn500WhenDynamoDBFails() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("John", "Smith", TEST_EMAIL_CUSTOMER, "Test123!"),
                context, null
        );
        assertEquals(500, response.getStatusCode());
    }
}
