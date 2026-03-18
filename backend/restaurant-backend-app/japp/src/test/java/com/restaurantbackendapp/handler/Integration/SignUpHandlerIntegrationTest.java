package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.auth.SignUpHandler;
import com.restaurantbackendapp.model.enums.UserRole;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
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
class SignUpHandlerIntegrationTest {
    // AWS Config
    private static String userPoolId;
    private static String tablePrefix;

    // Test data
    private static final String TEST_EMAIL_CUSTOMER = "doNotTakeThisEmailForCustomer@example.com";
    private static final String TEST_EMAIL_WAITER = "doNotTakeThisEmailForWaiter@example.com";
    private static final String TEST_EMAIL_ADMIN = "doNotTakeThisEmailForAdmin@example.com";
    private static final String VALID_PASSWORD = "Test123!";
    private static final String FIRST_NAME = "Integration";
    private static final String LAST_NAME = "Test";

    private static CognitoIdentityProviderClient cognito;
    private static DynamoDbClient dynamoDB;
    private static SignUpHandler handler;
    private static Context context;

    @BeforeAll
    static void setUp() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory("../")
                    .filename("test.env")
                    .ignoreIfMissing()
                    .load();

            userPoolId = getFromDotenvOrEnv(dotenv, "COGNITO_USER_POOL_ID");
            String clientId = getFromDotenvOrEnv(dotenv, "COGNITO_CLIENT_ID");
            tablePrefix = getFromDotenvOrEnv(dotenv, "TABLE_PREFIX");

            AwsCredentialsProvider credentialsProvider = AwsTestCredentialsProvider.create(dotenv);

            Region region = getRegionFromEnvOrDefault(dotenv);
            cognito = CognitoIdentityProviderClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            dynamoDB = DynamoDbClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            ObjectMapper objectMapper = new ObjectMapper();
            handler = new SignUpHandler(clientId, userPoolId, tablePrefix, objectMapper, cognito, dynamoDB);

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
        // Clean up Cognito users after tests
        deleteUserFromCognito(TEST_EMAIL_CUSTOMER);
        deleteUserFromCognito(TEST_EMAIL_WAITER);
        deleteUserFromCognito(TEST_EMAIL_ADMIN);

        // Clean up DynamoDB users after tests
        deleteUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
        deleteUserFromDynamoDB(TEST_EMAIL_WAITER);
        deleteUserFromDynamoDB(TEST_EMAIL_ADMIN);

        cognito.close();
        dynamoDB.close();
    }

    private APIGatewayProxyRequestEvent buildRequest(String firstName, String lastName,
                                                     String email, String password) {
        var body = String.format(
                "{\"firstName\":\"%s\",\"lastName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
                firstName, lastName, email, password
        );
        var request = new APIGatewayProxyRequestEvent().withBody(body);
        System.out.println("Request body: " + request.getBody());
        return request;
    }

    // ===== HAPPY PATH =====

    @Test
    @Order(1)
    void shouldRegisterCustomerSuccessfully() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_CUSTOMER, VALID_PASSWORD),
                context, null // we have no path params in sign-up endpoint
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(201, response.getStatusCode());

        // Verify user exists in DynamoDB
        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
        assertNotNull(item);
        assertEquals(TEST_EMAIL_CUSTOMER, item.get("email").s());
        assertEquals(FIRST_NAME, item.get("firstName").s());
        assertEquals(LAST_NAME, item.get("lastName").s());
        assertEquals(UserRole.CUSTOMER.toString(), item.get("role").s());
    }

    // ===== ROLE ASSIGNMENT =====

    @Test
    @Order(2)
    void shouldAssignWaiterRoleWhenEmailInStaffList() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_WAITER, VALID_PASSWORD),
                context, null
        );

        assertEquals(201, response.getStatusCode());

        // Verify WAITER role in DynamoDB
        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_WAITER);
        assertNotNull(item);
        assertEquals(UserRole.WAITER.toString(), item.get("role").s());

        // Verify WAITER group in Cognito
        assertTrue(isUserInCognitoGroup(TEST_EMAIL_WAITER, UserRole.WAITER.toString()));
    }

    @Test
    @Order(3)
    void shouldAssignAdminRoleWhenEmailInStaffListAsAdmin() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_ADMIN, VALID_PASSWORD),
                context, null
        );

        assertEquals(201, response.getStatusCode());

        // Verify ADMIN role in DynamoDB
        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_ADMIN);
        assertNotNull(item);
        assertEquals(UserRole.ADMIN.toString(), item.get("role").s());

        // Verify ADMIN group in Cognito
        assertTrue(isUserInCognitoGroup(TEST_EMAIL_ADMIN, UserRole.ADMIN.toString()));
    }

    // ===== UNKNOWN FIELD 400 =====

    @Test
    @Order(4)
    void shouldReturn400WhenUnknownFieldProvided() {
        var request = new APIGatewayProxyRequestEvent().withBody(
                "{\"firstName\":\"" + FIRST_NAME + "\",\"lastName\":\"" + LAST_NAME + "\"," +
                        "\"email\":\"" + TEST_EMAIL_CUSTOMER + "\",\"password\":\"" + VALID_PASSWORD + "\"," +
                        "\"unknownField\":\"oops\"}"
        );

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
    }

    // ===== DUPLICATE EMAIL =====

    @Test
    @Order(5)
    void shouldReturn409WhenEmailAlreadyExists() {
        // Try to register same customer email again
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_CUSTOMER, VALID_PASSWORD),
                context, null
        );

        assertEquals(409, response.getStatusCode());
    }

    // ===== DATA PERSISTENCE =====

    @Test
    @Order(6)
    void shouldPersistAllUserDataInDynamoDB() {
        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_CUSTOMER);

        assertNotNull(item);
        assertNotNull(item.get("userId"));
        assertEquals(TEST_EMAIL_CUSTOMER, item.get("email").s());
        assertEquals(FIRST_NAME, item.get("firstName").s());
        assertEquals(LAST_NAME, item.get("lastName").s());
        assertEquals(UserRole.CUSTOMER.toString(), item.get("role").s());
        assertNotNull(item.get("createdAt"));
        assertNotNull(item.get("updatedAt"));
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

    private static boolean isUserInCognitoGroup(String email, String groupName) {
        // Retry up to 5 times with 1 second delay (eventual consistency)
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                ListUsersResponse usersResponse = cognito.listUsers(
                        ListUsersRequest.builder()
                                .userPoolId(userPoolId)
                                .filter("email = \"" + email + "\"")
                                .build()
                );

                if (usersResponse.users().isEmpty()) {
                    System.out.println("Attempt " + attempt + ": User not found in Cognito: " + email);
                    Thread.sleep(1000);
                    continue;
                }

                String cognitoUsername = usersResponse.users().get(0).username();

                ListUsersInGroupResponse groupResponse = cognito.listUsersInGroup(
                        ListUsersInGroupRequest.builder()
                                .userPoolId(userPoolId)
                                .groupName(groupName)
                                .build()
                );

                boolean found = groupResponse.users().stream()
                        .anyMatch(user -> user.username().equals(cognitoUsername));

                if (found) return true;

                System.out.println("Attempt " + attempt + ": User not in group yet, retrying...");
                Thread.sleep(1000);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    private static void deleteUserFromCognito(String email) {
        try {
            cognito.adminDeleteUser(
                    AdminDeleteUserRequest.builder()
                            .userPoolId(userPoolId)
                            .username(email)
                            .build()
            );
        } catch (Exception e) {
            System.out.println("Could not delete Cognito user: " + email);
        }
    }

    private static void deleteUserFromDynamoDB(String email) {
        try {
            dynamoDB.deleteItem(
                    DeleteItemRequest.builder()
                            .tableName(tablePrefix + "-Users")
                            .key(Map.of("userId", AttributeValue.builder().s(email).build()))
                            .build()
            );
        } catch (Exception e) {
            System.out.println("Could not delete DynamoDB user: " + email);
        }
    }
}