//package com.restaurantbackendapp.handler;
//
//import com.amazonaws.services.lambda.runtime.Context;
//import com.amazonaws.services.lambda.runtime.LambdaLogger;
//import io.github.cdimascio.dotenv.Dotenv;
//import org.junit.jupiter.api.*;
//import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
//import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
//import software.amazon.awssdk.regions.Region;
//import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
//import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
//import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
//import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
//import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
//import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
//import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
//import software.amazon.awssdk.services.sts.StsClient;
//import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
//import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
//import software.amazon.awssdk.services.sts.model.Credentials;
//
//import java.util.HashMap;
//import java.util.Map;
//
//import static org.junit.jupiter.api.Assertions.*;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.when;
//
//@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
//class SignUpHandlerIntegrationTest {
//
//    // AWS Config
//    private static final String REGION = "eu-north-1";
//    private static final String USER_POOL_ID = "eu-north-1_sKwUaDgX0";
//    private static final String CLIENT_ID = "6dq3nubjddrj6qlupnvitm9cue";
//    private static final String TABLE_PREFIX = "dev";
//
//    // Test data
//    private static final String TEST_EMAIL_CUSTOMER = "customer1@test.com";
//    private static final String TEST_EMAIL_WAITER = "waiter1@test.com";
//    private static final String TEST_EMAIL_ADMIN = "admin1@test.com";
//    private static final String VALID_PASSWORD = "Test123!@#";
//    private static final String FIRST_NAME = "Integration";
//    private static final String LAST_NAME = "Test";
//
//    private static CognitoIdentityProviderClient cognito;
//    private static DynamoDbClient dynamoDB;
//    private static SignUpHandler handler;
//    private static Context context;
//
//    @BeforeAll
//    static void setUp() {
//        try {
//            Dotenv dotenv = Dotenv.configure()
//                    .directory("../")
//                    .filename("test.env")
//                    .ignoreIfMissing()
//                    .load();
//
//            String accessKey = dotenv.get("AWS_ACCESS_KEY_ID", System.getenv("AWS_ACCESS_KEY_ID"));
//            String secretKey = dotenv.get("AWS_SECRET_ACCESS_KEY", System.getenv("AWS_SECRET_ACCESS_KEY"));
//            String sessionToken = dotenv.get("AWS_SESSION_TOKEN", System.getenv("AWS_SESSION_TOKEN"));
//
//            System.out.println("AWS_ACCESS_KEY_ID: " + accessKey);
//
//            AwsSessionCredentials basicCredentials = AwsSessionCredentials.create(
//                    accessKey, secretKey, sessionToken
//            );
//
//            StsClient sts = StsClient.builder()
//                    .region(Region.of(REGION))
//                    .credentialsProvider(StaticCredentialsProvider.create(basicCredentials))
//                    .build();
//
//            AssumeRoleResponse assumeRoleResponse = sts.assumeRole(
//                    AssumeRoleRequest.builder()
//                            .roleArn("arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5")
//                            .roleSessionName("integration-test-session")
//                            .build()
//            );
//
//            Credentials roleCredentials = assumeRoleResponse.credentials();
//
//            StaticCredentialsProvider credentialsProvider = StaticCredentialsProvider.create(
//                    AwsSessionCredentials.create(
//                            roleCredentials.accessKeyId(),
//                            roleCredentials.secretAccessKey(),
//                            roleCredentials.sessionToken()
//                    )
//            );
//
//            cognito = CognitoIdentityProviderClient.builder()
//                    .region(Region.of(REGION))
//                    .credentialsProvider(credentialsProvider)
//                    .build();
//
//            dynamoDB = DynamoDbClient.builder()
//                    .region(Region.of(REGION))
//                    .credentialsProvider(credentialsProvider)
//                    .build();
//
//            handler = new SignUpHandler(cognito, dynamoDB, USER_POOL_ID, CLIENT_ID, TABLE_PREFIX);
//            context = mock(Context.class);
//            LambdaLogger logger = mock(LambdaLogger.class);
//            when(context.getLogger()).thenReturn(logger);
//
//            System.out.println("setUp completed successfully");
//
//        } catch (Exception e) {
//            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
//            e.printStackTrace();
//        }
//    }
//
//    @AfterAll
//    static void tearDown() {
//        // Clean up Cognito users after tests
//        deleteUserFromCognito(TEST_EMAIL_CUSTOMER);
//        deleteUserFromCognito(TEST_EMAIL_WAITER);
//        deleteUserFromCognito(TEST_EMAIL_ADMIN);
//
//        // Clean up DynamoDB users after tests
//        deleteUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
//        deleteUserFromDynamoDB(TEST_EMAIL_WAITER);
//        deleteUserFromDynamoDB(TEST_EMAIL_ADMIN);
//
//        cognito.close();
//        dynamoDB.close();
//    }
//
//    private Map<String, Object> buildRequest(String firstName, String lastName,
//                                             String email, String password) {
//        Map<String, Object> request = new HashMap<>();
//        request.put("body", String.format(
//                "{\"firstName\":\"%s\",\"lastName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
//                firstName, lastName, email, password
//        ));
//        System.out.println("Request body: " + request.get("body"));
//        return request;
//    }
//
//    // ===== HAPPY PATH =====
//
//    @Test
//    @Order(1)
//    void shouldRegisterCustomerSuccessfully() {
//        Map<String, Object> response = handler.handle(
//                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_CUSTOMER, VALID_PASSWORD),
//                context
//        );
//
//        System.out.println("Response: " + response.get("body"));
//        assertEquals(201, response.get("statusCode"));
//
//        // Verify user exists in DynamoDB
//        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
//        assertNotNull(item);
//        assertEquals(TEST_EMAIL_CUSTOMER, item.get("email").s());
//        assertEquals(FIRST_NAME, item.get("firstName").s());
//        assertEquals(LAST_NAME, item.get("lastName").s());
//        assertEquals("CUSTOMER", item.get("role").s());
//    }
//
//    // ===== ROLE ASSIGNMENT =====
//
//    @Test
//    @Order(2)
//    void shouldAssignWaiterRoleWhenEmailInStaffList() {
//        Map<String, Object> response = handler.handle(
//                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_WAITER, VALID_PASSWORD),
//                context
//        );
//
//        assertEquals(201, response.get("statusCode"));
//
//        // Verify WAITER role in DynamoDB
//        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_WAITER);
//        assertNotNull(item);
//        assertEquals("WAITER", item.get("role").s());
//
//        // Verify WAITER group in Cognito
//        assertTrue(isUserInCognitoGroup(TEST_EMAIL_WAITER, "WAITER"));
//    }
//
//    @Test
//    @Order(3)
//    void shouldAssignAdminRoleWhenEmailInStaffListAsAdmin() {
//        Map<String, Object> response = handler.handle(
//                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_ADMIN, VALID_PASSWORD),
//                context
//        );
//
//        assertEquals(201, response.get("statusCode"));
//
//        // Verify ADMIN role in DynamoDB
//        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_ADMIN);
//        assertNotNull(item);
//        assertEquals("ADMIN", item.get("role").s());
//
//        // Verify ADMIN group in Cognito
//        assertTrue(isUserInCognitoGroup(TEST_EMAIL_ADMIN, "ADMIN"));
//    }
//
//    @Test
//    @Order(4)
//    void shouldAssignCustomerRoleWhenEmailNotInStaffList() {
//        // Verify CUSTOMER group in Cognito for the customer registered in test 1
//        assertTrue(isUserInCognitoGroup(TEST_EMAIL_CUSTOMER, "CUSTOMER"));
//    }
//
//    // ===== DUPLICATE EMAIL =====
//
//    @Test
//    @Order(5)
//    void shouldReturn409WhenEmailAlreadyExists() {
//        // Try to register same customer email again
//        Map<String, Object> response = handler.handle(
//                buildRequest(FIRST_NAME, LAST_NAME, TEST_EMAIL_CUSTOMER, VALID_PASSWORD),
//                context
//        );
//
//        assertEquals(409, response.get("statusCode"));
//    }
//
//    // ===== DATA PERSISTENCE =====
//
//    @Test
//    @Order(6)
//    void shouldPersistAllUserDataInDynamoDB() {
//        Map<String, AttributeValue> item = getUserFromDynamoDB(TEST_EMAIL_CUSTOMER);
//
//        assertNotNull(item);
//        assertNotNull(item.get("userId"));
//        assertEquals(TEST_EMAIL_CUSTOMER, item.get("email").s());
//        assertEquals(FIRST_NAME, item.get("firstName").s());
//        assertEquals(LAST_NAME, item.get("lastName").s());
//        assertEquals("CUSTOMER", item.get("role").s());
//        assertNotNull(item.get("createdAt"));
//        assertNotNull(item.get("updatedAt"));
//    }
//
//    // ===== HELPERS =====
//
//    private static Map<String, AttributeValue> getUserFromDynamoDB(String email) {
//        Map<String, AttributeValue> expressionValues = new HashMap<>();
//        expressionValues.put(":email", AttributeValue.builder().s(email).build());
//
//        ScanResponse response = dynamoDB.scan(
//                ScanRequest.builder()
//                        .tableName(TABLE_PREFIX + "-Users")
//                        .filterExpression("email = :email")
//                        .expressionAttributeValues(expressionValues)
//                        .build()
//        );
//
//        return response.count() > 0 ? response.items().get(0) : null;
//    }
//
//    private static boolean isUserInCognitoGroup(String email, String groupName) {
//        // First get the user's Cognito username (UUID) by email
//        ListUsersResponse usersResponse = cognito.listUsers(
//                ListUsersRequest.builder()
//                        .userPoolId(USER_POOL_ID)
//                        .filter("email = \"" + email + "\"")
//                        .build()
//        );
//
//        if (usersResponse.users().isEmpty()) {
//            System.out.println("User not found in Cognito: " + email);
//            return false;
//        }
//
//        String cognitoUsername = usersResponse.users().get(0).username();
//        System.out.println("Found Cognito username: " + cognitoUsername + " for email: " + email);
//
//        // Now check if this username is in the group
//        ListUsersInGroupResponse groupResponse = cognito.listUsersInGroup(
//                ListUsersInGroupRequest.builder()
//                        .userPoolId(USER_POOL_ID)
//                        .groupName(groupName)
//                        .build()
//        );
//
//        return groupResponse.users().stream()
//                .anyMatch(user -> user.username().equals(cognitoUsername));
//    }
//
//    private static void deleteUserFromCognito(String email) {
//        try {
//            cognito.adminDeleteUser(
//                    AdminDeleteUserRequest.builder()
//                            .userPoolId(USER_POOL_ID)
//                            .username(email)
//                            .build()
//            );
//        } catch (Exception e) {
//            System.out.println("Could not delete Cognito user: " + email);
//        }
//    }
//
//    private static void deleteUserFromDynamoDB(String email) {
//        try {
//            dynamoDB.deleteItem(
//                    DeleteItemRequest.builder()
//                            .tableName(TABLE_PREFIX + "-Users")
//                            .key(Map.of("userId", AttributeValue.builder().s(email).build()))
//                            .build()
//            );
//        } catch (Exception e) {
//            System.out.println("Could not delete DynamoDB user: " + email);
//        }
//    }
//}
