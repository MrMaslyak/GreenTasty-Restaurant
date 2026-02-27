//package com.restaurantbackendapp.handler;
//
//import com.amazonaws.services.lambda.runtime.Context;
//import com.amazonaws.services.lambda.runtime.LambdaLogger;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.Mock;
//import org.mockito.junit.jupiter.MockitoExtension;
//import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
//import software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpResponse;
//import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;
//import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
//import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
//import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
//
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.Mockito.when;
//
//@ExtendWith(MockitoExtension.class)
//public class SignUpHandlerTest {
//
//    @Mock
//    private CognitoIdentityProviderClient cognito;
//
//    @Mock
//    private DynamoDbClient dynamoDB;
//
//    @Mock
//    private Context context;
//
//    @Mock
//    private LambdaLogger logger;
//
//    private SignUpHandler handler;
//
//    @BeforeEach
//    void setUp() {
//        when(context.getLogger()).thenReturn(logger);
//        handler = new SignUpHandler(cognito, dynamoDB, "test-pool-id", "test-client-id", "dev");
//    }
//
//    private Map<String, Object> buildRequest(String firstName, String lastName,
//                                             String email, String password) {
//        Map<String, Object> request = new HashMap<>();
//        request.put("body", String.format(
//                "{\"firstName\":\"%s\",\"lastName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
//                firstName, lastName, email, password
//        ));
//        return request;
//    }
//
//    // ===== SUCCESS =====
//
//    @Test
//    void shouldReturn201WhenValidRequest() {
//        // Mock DynamoDB - user does not exist
//        when(dynamoDB.scan(any(ScanRequest.class)))
//                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build())  // isExist check
//                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build()); // StaffEmailList check
//
//        // Mock Cognito
//        when(cognito.signUp(any(software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest.class)))
//                .thenReturn(SignUpResponse.builder().build());
//
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "Test123!@#"),
//                context
//        );
//
//        assertEquals(201, response.get("statusCode"));
//    }
//
//    // ===== VALIDATION 400 =====
//
//    @Test
//    void shouldReturn400WhenFirstNameIsEmpty() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("", "Smith", "john@example.com", "Test123!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenLastNameIsEmpty() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "", "john@example.com", "Test123!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenEmailIsEmpty() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "", "Test123!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenEmailIsInvalid() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "invalid-email", "Test123!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenPasswordIsEmpty() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", ""),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenPasswordTooShort() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "T1!a"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenPasswordNoUppercase() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "test123!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenPasswordNoLowercase() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "TEST123!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenPasswordNoDigit() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "TestABC!@#"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn400WhenPasswordNoSpecialChar() {
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "TestABC123"),
//                context
//        );
//        assertEquals(400, response.get("statusCode"));
//    }
//
//    // ===== EMAIL EXISTS 409 =====
//
//    @Test
//    void shouldReturn409WhenEmailAlreadyExistsInDynamoDB() {
//        when(dynamoDB.scan(any(ScanRequest.class)))
//                .thenReturn(ScanResponse.builder().count(1).build());
//
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "Test123!@#"),
//                context
//        );
//        assertEquals(409, response.get("statusCode"));
//    }
//
//    @Test
//    void shouldReturn409WhenCognitoThrowsUsernameExistsException() {
//        when(dynamoDB.scan(any(ScanRequest.class)))
//                .thenReturn(ScanResponse.builder().count(0).items(List.of()).build());
//
//        when(cognito.signUp(any(software.amazon.awssdk.services.cognitoidentityprovider.model.SignUpRequest.class)))
//                .thenThrow(UsernameExistsException.builder().message("Email address already exists").build());
//
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "Test123!@#"),
//                context
//        );
//        assertEquals(409, response.get("statusCode"));
//    }
//
//    // ===== SERVER ERROR 500 =====
//
//    @Test
//    void shouldReturn500WhenDynamoDBFails() {
//        when(dynamoDB.scan(any(ScanRequest.class)))
//                .thenThrow(new RuntimeException("DynamoDB connection failed"));
//
//        Map<String, Object> response = handler.handle(
//                buildRequest("John", "Smith", "john@example.com", "Test123!@#"),
//                context
//        );
//        assertEquals(500, response.get("statusCode"));
//    }
//}
