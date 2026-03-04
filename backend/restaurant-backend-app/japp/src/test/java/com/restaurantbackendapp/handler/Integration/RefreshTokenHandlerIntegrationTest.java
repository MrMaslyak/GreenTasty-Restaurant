package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.RefreshTokenHandler;
import com.restaurantbackendapp.handler.SignInHandler;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;

import java.util.Map;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Disabled("Disabled due to ongoing architectural changes.")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RefreshTokenHandlerIntegrationTest {
    // Test data
    private static final String TEST_EMAIL_CUSTOMER = "example@grestaurant.com";
    private static final String VALID_PASSWORD = "Test123!";

    private static String validRefreshToken;

    private static CognitoIdentityProviderClient cognitoClient;
    private static RefreshTokenHandler handler;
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

            AwsCredentialsProvider credentialsProvider = AwsTestCredentialsProvider.create(dotenv);

            Region region = getRegionFromEnvOrDefault(dotenv);
            cognitoClient = CognitoIdentityProviderClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            ObjectMapper objectMapper = new ObjectMapper();
            handler = new RefreshTokenHandler(cognitoClientId, objectMapper, cognitoClient);

            //Creating a valid token
            SignInHandler signInHandler = new SignInHandler(cognitoClientId, cognitoUserPoolId, objectMapper, cognitoClient);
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

    @AfterAll
    static void tearDown() {
        if (cognitoClient != null)
            cognitoClient.close();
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

        assertFalse(extractField(response, "accessToken").isEmpty(), "accessToken must be present");
        assertFalse(extractField(response, "idToken").isEmpty(), "idToken must be present");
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