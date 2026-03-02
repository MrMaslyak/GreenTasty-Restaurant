package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.RefreshTokenHandler;
import com.restaurantbackendapp.handler.SignInHandler;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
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

@Disabled("Disabled due to ongoing architectural changes.")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RefreshTokenHandlerIntegrationTest {

    // AWS Config
    private static final String REGION = "eu-north-1";
    private static final String USER_POOL_ID = "eu-north-1_sKwUaDgX0";
    private static final String CLIENT_ID = "6dq3nubjddrj6qlupnvitm9cue";

    // Test data
    private static final String TEST_EMAIL_CUSTOMER = "example@grestaurant.com";
    private static final String VALID_PASSWORD = "Test123!";

    private static String validRefreshToken;

    private static RefreshTokenHandler handler;
    private static SignInHandler signInHandler;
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

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            //Створення валідного токену
            signInHandler = new SignInHandler();
            handler = new RefreshTokenHandler();

            APIGatewayProxyResponseEvent signInResponse = signInHandler.handle(
                    buildSignInRequest(TEST_EMAIL_CUSTOMER, VALID_PASSWORD), context, null);

            assertEquals(200, signInResponse.getStatusCode(), "SignIn must succeed to obtain refreshToken");

            validRefreshToken = extractField(signInResponse, "refreshToken");
            assertNotNull(validRefreshToken, "refreshToken must be present after sign-in");
            System.out.println("setUp completed. refreshToken obtained.");

        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    private static APIGatewayProxyRequestEvent buildSignInRequest(String email, String password) {
        String body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        return new APIGatewayProxyRequestEvent().withBody(body);
    }

    private APIGatewayProxyRequestEvent buildRequest(String refreshToken) {
        String body = String.format("{\"refreshToken\":\"%s\"}", refreshToken);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent().withBody(body);
        System.out.println("Request body: " + request.getBody());
        return request;
    }

    private static String extractField(APIGatewayProxyResponseEvent response, String field) throws Exception {
        return new ObjectMapper().readTree(response.getBody()).path(field).asText(null);
    }

    // ===== SUCCESS =====

    @Test
    @Order(1)
    void shouldReturn200WithValidRefreshToken() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(validRefreshToken), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        assertFalse(extractField(response, "accessToken").isEmpty(), "accessToken має бути присутній");
        assertFalse(extractField(response, "idToken").isEmpty(), "idToken має бути присутній");
    }

    // ===== RESPONSE STRUCTURE =====

    @Test
    @Order(2)
    void responseShouldHaveContentTypeHeader() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(validRefreshToken), context, null);

        assertEquals(200, response.getStatusCode());

        Map<String, String> headers = response.getHeaders();
        assertNotNull(headers);
        assertEquals("application/json", headers.get("Content-Type"));
    }

    // ===== VALIDATION 400 =====

    @Test
    @Order(3)
    void shouldReturn400WhenRefreshTokenIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(""), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    @Test
    @Order(4)
    void shouldReturn400WhenBodyIsNull() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent().withBody(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
    }

    // ===== UNAUTHORIZED 401 =====

    @Test
    @Order(5)
    void shouldReturn401WhenRefreshTokenIsInvalid() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("this-is-not-a-valid-token"), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());
    }

    @Test
    @Order(6)
    void shouldReturn401WhenRefreshTokenIsExpired() {
        String expiredToken = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0IiwiZXhwIjoxfQ.invalid";

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(expiredToken), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());
    }
}