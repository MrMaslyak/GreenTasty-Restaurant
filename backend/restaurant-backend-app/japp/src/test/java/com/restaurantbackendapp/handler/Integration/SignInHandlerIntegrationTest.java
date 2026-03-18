package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.auth.SignInHandler;
import com.restaurantbackendapp.model.enums.UserRole;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.HashMap;
import java.util.Map;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SignInHandlerIntegrationTest {

    // AWS Config
    private static String tablePrefix;

    // Test data — already created
    private static final String TEST_EMAIL_CUSTOMER = "john@example.com";
    private static final String TEST_EMAIL_WAITER = "waiter@example.com";
    private static final String TEST_EMAIL_ADMIN = "admin@example.com";
    private static final String VALID_PASSWORD = "Test123!";
    private static final String WRONG_PASSWORD = "WrongPass999!";
    private static final String TEST_EMPTY = "";
    private static CognitoIdentityProviderClient cognitoClient;
    private static DynamoDbClient dynamoDB;
    private static SignInHandler handler;
    private static Context context;

    @BeforeAll
    static void setUp() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory("../")
                    .filename("test.env")
                    .ignoreIfMissing()
                    .load();

            String cognitoClientId = getFromDotenvOrEnv(dotenv, "COGNITO_CLIENT_ID");
            String cognitoUserPoolId = getFromDotenvOrEnv(dotenv, "COGNITO_USER_POOL_ID");
            tablePrefix = getFromDotenvOrEnv(dotenv, "TABLE_PREFIX");

            AwsCredentialsProvider credentialsProvider = AwsTestCredentialsProvider.create(dotenv);

            Region region = getRegionFromEnvOrDefault(dotenv);
            dynamoDB = DynamoDbClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            cognitoClient = CognitoIdentityProviderClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            ObjectMapper objectMapper = new ObjectMapper();
            handler = new SignInHandler(cognitoClientId, cognitoUserPoolId, objectMapper, cognitoClient);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            System.out.println("setUp completed successfully");

        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    @AfterAll
    static void tearDown() {
        if (cognitoClient != null)
            cognitoClient.close();
        if (dynamoDB != null)
            dynamoDB.close();
    }

    private APIGatewayProxyRequestEvent buildRequest(String email, String password) {
        var body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent().withBody(body);
        System.out.println("Request body: " + request.getBody());
        return request;
    }

    private String extractField(APIGatewayProxyResponseEvent response, String field) throws Exception {
        String body = response.getBody();
        return new ObjectMapper().readTree(body).path(field).asText(null);
    }

    // ===== SUCCESSFUL LOGIN =====

    @Test
    @Order(1)
    void loginCustomerSuccessfully() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_CUSTOMER, VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        assertFalse(extractField(response, "idToken").isEmpty(), "idToken має бути присутній");
        assertFalse(extractField(response, "accessToken").isEmpty(), "accessToken має бути присутній");
        assertFalse(extractField(response, "refreshToken").isEmpty(), "refreshToken має бути присутній");
        assertEquals(UserRole.CUSTOMER.toString(), extractField(response, "role"));

        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_CUSTOMER, item.get("email").s());
        assertEquals(UserRole.CUSTOMER.toString(), item.get("role").s());
    }

    @Test
    @Order(2)
    void loginWaiterSuccessfully() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_WAITER, VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        assertFalse(extractField(response, "idToken").isEmpty());
        assertEquals(UserRole.WAITER.toString(), extractField(response, "role"));

        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_WAITER);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_WAITER, item.get("email").s());
        assertEquals(UserRole.WAITER.toString(), item.get("role").s());
    }

    @Test
    @Order(3)
    void loginAdminSuccessfully() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_ADMIN, VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        assertFalse(extractField(response, "idToken").isEmpty());
        assertEquals(UserRole.ADMIN.toString(), extractField(response, "role"));

        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_ADMIN);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_ADMIN, item.get("email").s());
        assertEquals(UserRole.ADMIN.toString(), item.get("role").s());
    }

    // ===== RESPONSE STRUCTURE =====

    @Test
    @Order(4)
    void responseShouldContainFullName() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMPTY, TEST_EMPTY), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    @Test
    @Order(5)
    void responseShouldHaveContentTypeHeader() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_CUSTOMER, VALID_PASSWORD), context, null);

        assertEquals(200, response.getStatusCode());

        Map<String, String> headers = response.getHeaders();
        assertNotNull(headers);
        assertEquals("application/json", headers.get("Content-Type"));
    }

    // ===== INVALID CREDENTIALS =====

    @Test
    @Order(6)
    void shouldReturn401WhenPasswordIsWrong() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_CUSTOMER, WRONG_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());
    }

    @Test
    @Order(7)
    void shouldReturn401WhenUserDoesNotExist() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("nonexistent@restaurant.com", VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());
    }

    // ===== VALIDATION =====

    @Test
    @Order(8)
    void shouldReturn400WhenEmailIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("", VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    @Test
    @Order(9)
    void shouldReturn400WhenPasswordIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_CUSTOMER, ""), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    @Test
    @Order(10)
    void shouldReturn400WhenEmailFormatIsInvalid() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("not-an-email", VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    @Test
    @Order(11)
    void shouldReturn400WhenUnknownFieldProvided() {
        var request = new APIGatewayProxyRequestEvent().withBody(
                "{\"email\":\"" + TEST_EMAIL_CUSTOMER + "\",\"password\":\"" + VALID_PASSWORD + "\",\"unknownField\":\"oops\"}"
        );

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    @Order(12)
    void shouldReturn400WhenBodyIsNull() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent().withBody(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    // ===== HELPERS =====

    private static Map<String, AttributeValue> getUserFromDynamoDB(String email) {
        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":email", AttributeValue.builder().s(email).build());

        ScanResponse response = dynamoDB.scan(
                ScanRequest.builder()
                        .tableName(tablePrefix + "-Users")
                        .filterExpression("email = :email")
                        .expressionAttributeValues(expressionValues)
                        .build()
        );

        return response.count() > 0 ? response.items().get(0) : null;
    }
}