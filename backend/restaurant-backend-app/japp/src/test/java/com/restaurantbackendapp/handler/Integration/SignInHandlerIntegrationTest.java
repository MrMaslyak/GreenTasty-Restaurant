package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.SignInHandler;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
import software.amazon.awssdk.services.sts.model.Credentials;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

//@Disabled("Disabled due to ongoing architectural changes.")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SignInHandlerIntegrationTest {

    // AWS Config
    private static final String REGION = "eu-north-1";
    private static final String USER_POOL_ID = "eu-north-1_sKwUaDgX0";
    private static final String CLIENT_ID = "6dq3nubjddrj6qlupnvitm9cue";
    private static final String TABLE_PREFIX = "dev";

    // Test data — already created
    private static final String TEST_EMAIL_CUSTOMER = "example@grestaurant.com";
    private static final String TEST_EMAIL_WAITER = "waiterExample@restaurant.com";
    private static final String TEST_EMAIL_ADMIN = "adminExample@restaurant.com";
    private static final String VALID_PASSWORD = "Test123!";
    private static final String WRONG_PASSWORD = "WrongPass999!";
    private static final String TEST_EMPTY = "";
    private static DynamoDbClient dynamoDB;
    private static SignInHandler handler;
    private static Context context;

    private static void setEnvFromDotenv(Dotenv dotenv) throws Exception {
        Map<String, String> toSet = new HashMap<>();
        toSet.put("AWS_REGION", dotenv.get("AWS_REGION", REGION));
        toSet.put("COGNITO_CLIENT_ID", dotenv.get("COGNITO_CLIENT_ID", CLIENT_ID));
        toSet.put("COGNITO_USER_POOL_ID", dotenv.get("COGNITO_USER_POOL_ID", USER_POOL_ID));

        Class<?> processEnvClass = Class.forName("java.lang.ProcessEnvironment");

        Field theEnvironmentField = processEnvClass.getDeclaredField("theEnvironment");
        theEnvironmentField.setAccessible(true);
        Map<String, String> env = (Map<String, String>) theEnvironmentField.get(null);
        env.putAll(toSet);

        Field theCaseInsensitiveEnvironmentField = processEnvClass.getDeclaredField("theCaseInsensitiveEnvironment");
        theCaseInsensitiveEnvironmentField.setAccessible(true);
        Map<String, String> ciEnv = (Map<String, String>) theCaseInsensitiveEnvironmentField.get(null);
        ciEnv.putAll(toSet);
    }

    @BeforeAll
    static void setUp() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory("../")
                    .filename("test.env")
                    .ignoreIfMissing()
                    .load();

            setEnvFromDotenv(dotenv);
            System.setProperty("aws.region", REGION);

            String accessKey = dotenv.get("AWS_ACCESS_KEY_ID", System.getenv("AWS_ACCESS_KEY_ID"));
            String secretKey = dotenv.get("AWS_SECRET_ACCESS_KEY", System.getenv("AWS_SECRET_ACCESS_KEY"));
            String sessionToken = dotenv.get("AWS_SESSION_TOKEN", System.getenv("AWS_SESSION_TOKEN"));

            System.out.println("AWS_ACCESS_KEY_ID: " + accessKey);

            AwsSessionCredentials basicCredentials = AwsSessionCredentials.create(
                    accessKey, secretKey, sessionToken
            );

            StsClient sts = StsClient.builder()
                    .region(Region.of(REGION))
                    .credentialsProvider(StaticCredentialsProvider.create(basicCredentials))
                    .build();

            AssumeRoleResponse assumeRoleResponse = sts.assumeRole(
                    AssumeRoleRequest.builder()
                            .roleArn("arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5")
                            .roleSessionName("integration-test-session")
                            .build()
            );

            Credentials roleCredentials = assumeRoleResponse.credentials();

            StaticCredentialsProvider credentialsProvider = StaticCredentialsProvider.create(
                    AwsSessionCredentials.create(
                            roleCredentials.accessKeyId(),
                            roleCredentials.secretAccessKey(),
                            roleCredentials.sessionToken()
                    )
            );

            Map<String, String> roleEnv = new HashMap<>();
            roleEnv.put("AWS_ACCESS_KEY_ID", roleCredentials.accessKeyId());
            roleEnv.put("AWS_SECRET_ACCESS_KEY", roleCredentials.secretAccessKey());
            roleEnv.put("AWS_SESSION_TOKEN", roleCredentials.sessionToken());

            Class<?> processEnvClass = Class.forName("java.lang.ProcessEnvironment");

            Field theEnvironmentField = processEnvClass.getDeclaredField("theEnvironment");
            theEnvironmentField.setAccessible(true);
            ((Map<String, String>) theEnvironmentField.get(null)).putAll(roleEnv);

            Field theCaseInsensitiveField = processEnvClass.getDeclaredField("theCaseInsensitiveEnvironment");
            theCaseInsensitiveField.setAccessible(true);
            ((Map<String, String>) theCaseInsensitiveField.get(null)).putAll(roleEnv);

            dynamoDB = DynamoDbClient.builder()
                    .region(Region.of(REGION))
                    .credentialsProvider(credentialsProvider)
                    .build();

            handler = new SignInHandler();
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

    private APIGatewayProxyRequestEvent buildRequest(String email, String password) {
        var body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent().withBody(body);
        System.out.println("Request body: " + request.getBody());
        return request;
    }

    private String extractField(APIGatewayProxyRequestEvent response, String field) throws Exception {
        String body = response.getBody();
        return new ObjectMapper().readTree(body).path(field).asText(null);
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
        assertEquals("CUSTOMER", extractField(response, "role"));

        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_CUSTOMER, item.get("email").s());
        assertEquals("CUSTOMER", item.get("role").s());
    }

    @Test
    @Order(2)
    void loginWaiterSuccessfully() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_WAITER, VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        assertFalse(extractField(response, "idToken").isEmpty());
        assertEquals("WAITER", extractField(response, "role"));

        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_WAITER);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_WAITER, item.get("email").s());
        assertEquals("WAITER", item.get("role").s());
    }

    @Test
    @Order(3)
    void loginAdminSuccessfully() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_ADMIN, VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        assertFalse(extractField(response, "idToken").isEmpty());
        assertEquals("ADMIN", extractField(response, "role"));

        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_ADMIN);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_ADMIN, item.get("email").s());
        assertEquals("ADMIN", item.get("role").s());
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
    void shouldReturn422WhenPasswordIsWrong() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(TEST_EMAIL_CUSTOMER, WRONG_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(422, response.getStatusCode());
    }

    @Test
    @Order(7)
    void shouldReturn422WhenUserDoesNotExist() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("nonexistent@restaurant.com", VALID_PASSWORD), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(422, response.getStatusCode());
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
                        .tableName(TABLE_PREFIX + "-Users")
                        .filterExpression("email = :email")
                        .expressionAttributeValues(expressionValues)
                        .build()
        );

        return response.count() > 0 ? response.items().get(0) : null;
    }
}