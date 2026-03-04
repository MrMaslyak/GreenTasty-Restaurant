package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.SignOutHandler;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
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

@Disabled
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SignOutHandlerIntegrationTest {

    private static String clientId;

    // Test data — already created users
    private static final String TEST_EMAIL_CUSTOMER = "example@grestaurant.com";
    private static final String VALID_PASSWORD = "Test123!";

    private static CognitoIdentityProviderClient cognito;
    private static SignOutHandler handler;
    private static Context context;
    private static String validIdToken;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeAll
    static void setUp() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory("../")
                    .filename("test.env")
                    .ignoreIfMissing()
                    .load();

            String accessKey = dotenv.get("AWS_ACCESS_KEY_ID", System.getenv("AWS_ACCESS_KEY_ID"));
            String secretKey = dotenv.get("AWS_SECRET_ACCESS_KEY", System.getenv("AWS_SECRET_ACCESS_KEY"));
            String sessionToken = dotenv.get("AWS_SESSION_TOKEN", System.getenv("AWS_SESSION_TOKEN"));
            // AWS Config
            String region = dotenv.get("AWS_REGION", "eu-north-1");
            String userPoolId = dotenv.get("COGNITO_USER_POOL_ID");
            clientId = dotenv.get("COGNITO_CLIENT_ID");

            AwsSessionCredentials basicCredentials = AwsSessionCredentials.create(
                    accessKey, secretKey, sessionToken
            );

            StsClient sts = StsClient.builder()
                    .region(Region.of(region))
                    .credentialsProvider(StaticCredentialsProvider.create(basicCredentials))
                    .build();

            AssumeRoleResponse assumeRoleResponse = sts.assumeRole(
                    AssumeRoleRequest.builder()
                            .roleArn("arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5")
                            .roleSessionName("integration-test-session")
                            .build()
            );

            Credentials roleCredentials = assumeRoleResponse.credentials();

            // Inject role credentials into env so SignOutHandler's static final COGNITO picks them up
            Map<String, String> roleEnv = new HashMap<>();
            roleEnv.put("AWS_ACCESS_KEY_ID", roleCredentials.accessKeyId());
            roleEnv.put("AWS_SECRET_ACCESS_KEY", roleCredentials.secretAccessKey());
            roleEnv.put("AWS_SESSION_TOKEN", roleCredentials.sessionToken());
            roleEnv.put("AWS_REGION", region);
            roleEnv.put("COGNITO_USER_POOL_ID", userPoolId);

            Class<?> processEnvClass = Class.forName("java.lang.ProcessEnvironment");

            Field theEnvironmentField = processEnvClass.getDeclaredField("theEnvironment");
            theEnvironmentField.setAccessible(true);
            ((Map<String, String>) theEnvironmentField.get(null)).putAll(roleEnv);

            try {
                Field theCaseInsensitiveField = processEnvClass.getDeclaredField("theCaseInsensitiveEnvironment");
                theCaseInsensitiveField.setAccessible(true);
                ((Map<String, String>) theCaseInsensitiveField.get(null)).putAll(roleEnv);
            } catch (NoSuchFieldException ignored) {}


            System.setProperty("aws.region", region);

            StaticCredentialsProvider credentialsProvider = StaticCredentialsProvider.create(
                    AwsSessionCredentials.create(
                            roleCredentials.accessKeyId(),
                            roleCredentials.secretAccessKey(),
                            roleCredentials.sessionToken()
                    )
            );

            // Build a separate Cognito client for test setup (sign-in to get tokens)
            cognito = CognitoIdentityProviderClient.builder()
                    .region(Region.of(region))
                    .credentialsProvider(credentialsProvider)
                    .build();

            // Sign in to get real tokens
            InitiateAuthResponse authResponse = cognito.initiateAuth(
                    InitiateAuthRequest.builder()
                            .authFlow(AuthFlowType.USER_PASSWORD_AUTH)
                            .clientId(clientId)
                            .authParameters(Map.of(
                                    "USERNAME", TEST_EMAIL_CUSTOMER,
                                    "PASSWORD", VALID_PASSWORD
                            ))
                            .build()
            );

            validIdToken = authResponse.authenticationResult().idToken();
            System.out.println("Tokens obtained successfully");

            handler = new SignOutHandler();
            Field userPoolIdField = SignOutHandler.class.getDeclaredField("USER_POOL_ID");
            userPoolIdField.setAccessible(true);
            userPoolIdField.set(null, userPoolId);

            Field cognitoField = SignOutHandler.class.getDeclaredField("COGNITO");
            cognitoField.setAccessible(true);
            cognitoField.set(null, cognito);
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
        if (cognito != null) cognito.close();
    }

    private APIGatewayProxyRequestEvent buildRequest(String authHeader) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        if (authHeader != null) {
            request.setHeaders(Map.of("Authorization", authHeader));
        }
        return request;
    }

    // ===== HAPPY PATH =====

    @Test
    @Order(1)
    void shouldSignOutSuccessfullyWithIdToken() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("Bearer " + validIdToken), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals("Successfully logged out", body.get("message"));
    }


    // ===== RESPONSE STRUCTURE =====

    @Test
    @Order(2)
    void responseShouldHaveCorrectHeaders() throws Exception {
        // Sign in again to get a fresh token (previous one was invalidated in test 1)
        InitiateAuthResponse authResponse = cognito.initiateAuth(
                InitiateAuthRequest.builder()
                        .authFlow(AuthFlowType.USER_PASSWORD_AUTH)
                        .clientId(clientId)
                        .authParameters(Map.of(
                                "USERNAME", TEST_EMAIL_CUSTOMER,
                                "PASSWORD", VALID_PASSWORD
                        ))
                        .build()
        );
        String freshToken = authResponse.authenticationResult().idToken();

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("Bearer " + freshToken), context, null);

        assertEquals(200, response.getStatusCode());

        Map<String, String> headers = response.getHeaders();
        assertNotNull(headers);
        assertEquals("application/json", headers.get("Content-Type"));
        assertEquals("*", headers.get("Access-Control-Allow-Origin"));
    }

    @Test
    @Order(3)
    void responseShouldContainValidJsonBody() throws Exception {
        // Sign in again for a fresh token
        InitiateAuthResponse authResponse = cognito.initiateAuth(
                InitiateAuthRequest.builder()
                        .authFlow(AuthFlowType.USER_PASSWORD_AUTH)
                        .clientId(clientId)
                        .authParameters(Map.of(
                                "USERNAME", TEST_EMAIL_CUSTOMER,
                                "PASSWORD", VALID_PASSWORD
                        ))
                        .build()
        );
        String freshToken = authResponse.authenticationResult().idToken();

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("Bearer " + freshToken), context, null);

        assertNotNull(response.getBody());
        // Assert body is valid JSON and contains "message" field
        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertTrue(body.containsKey("message"));
    }

    // ===== AUTH FAILURES =====

    @Test
    @Order(4)
    void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Content-Type", "application/json"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());

        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals("Authorization header is required", body.get("message"));
    }

    @Test
    @Order(5)
    void shouldReturn401WhenAuthorizationHeaderIsBlank() throws Exception {
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "   ");
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(headers);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());

        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals("Authorization header is required", body.get("message"));
    }

    @Test
    @Order(6)
    void shouldReturn401WhenHeadersAreNull() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());

        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals("Authorization header is required", body.get("message"));
    }

    @Test
    @Order(7)
    void shouldReturn401WhenTokenIsMalformed() throws Exception {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("Bearer not.a.valid.jwt.at.all"), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());

        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertNotNull(body.get("message"));
    }

    @Test
    @Order(8)
    void shouldReturn401WhenTokenIsExpiredOrInvalid() throws Exception {
        // Use a syntactically valid but expired/fake JWT
        String expiredToken = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9" +
                ".eyJzdWIiOiJ0ZXN0dXNlciIsImV4cCI6MTYwMDAwMDAwMH0" +
                ".invalidsignature";

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("Bearer " + expiredToken), context, null);

        System.out.println("Response: " + response.getBody());
        assertEquals(401, response.getStatusCode());

        Map<String, Object> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals("No username claim in token", body.get("message"));
    }

}
