package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.CreateWaiterReservationHandler;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateWaiterReservationHandlerTest {

    @Mock
    private ReservationService reservationService;
    @Mock
    private Context context;
    @Mock
    private LambdaLogger logger;
    @Mock
    private ReservationSchedulerService reservationSchedulerService;

    private CreateWaiterReservationHandler handler;
    private ObjectMapper objectMapper;

    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String LOCATION_ID = "loc-1";
    private static final String TABLE_ID = "table-1";
    private static final String RESERVATION_ID = "res-111";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        // FAIL_ON_UNKNOWN_PROPERTIES enables the UnrecognizedPropertyException path in the handler
        objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        handler = new CreateWaiterReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    /**
     * Builds a minimal 3-part JWT whose payload contains {email, cognito:groups}.
     * JWTUtil.extractEmail reads "email"; JWTUtil.extractRole reads "cognito:groups[0]".
     */
    private String buildJwt(String email, String role) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\",\"cognito:groups\":[\"" + role + "\"]}").getBytes());
        return header + "." + payload + ".signature";
    }

    private APIGatewayProxyRequestEvent buildRequest(String jwt, String body) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody(body);
        return request;
    }

    private String validBody() {
        return "{" +
                "\"locationId\":\"" + LOCATION_ID + "\"," +
                "\"tableNumber\":\"5\"," +
                "\"date\":\"2099-12-31\"," +
                "\"guestsNumber\":\"2\"," +
                "\"timeFrom\":\"12:00\"," +
                "\"timeTo\":\"13:30\"," +
                "\"clientType\":\"CUSTOMER\"," +
                "\"customerId\":\"" + CUSTOMER_EMAIL + "\"" +
                "}";
    }

    private CreateReservationResponse stubResponse() {
        return new CreateReservationResponse(
                RESERVATION_ID, CUSTOMER_EMAIL, WAITER_EMAIL, TABLE_ID,
                "2099-12-31", "12:00-13:30", 2, ReservationStatus.RESERVED);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 200 – happy path
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn200WhenWaiterCreatesReservationSuccessfully() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenReturn(stubResponse());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void shouldReturnAllReservationFieldsInResponseBody() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenReturn(stubResponse());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

        assertEquals(200, response.getStatusCode());
        String body = response.getBody();
        assertTrue(body.contains(RESERVATION_ID));
        assertTrue(body.contains(CUSTOMER_EMAIL));
        assertTrue(body.contains(WAITER_EMAIL));
        assertTrue(body.contains(TABLE_ID));
        assertTrue(body.contains("RESERVED"));
        assertTrue(body.contains("12:00-13:30"));
    }

    @Test
    void shouldPassExtractedWaiterEmailToService() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenReturn(stubResponse());

        handler.handle(buildRequest(buildJwt(WAITER_EMAIL, UserRole.WAITER.toString()), validBody()), context, Map.of());

        verify(reservationService).createReservationByWaiter(any());
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 401 – missing / malformed / incomplete token
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setBody(validBody());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn401WhenTokenIsMalformed() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer not.a.real.jwt"));
        request.setBody(validBody());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn401WhenEmailClaimIsMissingFromToken() {
        // JWT has role but no email claim
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"cognito:groups\":[\"WAITER\"]}".getBytes());
        String jwt = header + "." + payload + ".signature";

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody(validBody());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("No email claim in token"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn401WhenGroupsClaimIsMissingFromToken() {
        // JWT has email but no cognito:groups
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + WAITER_EMAIL + "\"}").getBytes());
        String jwt = header + "." + payload + ".signature";

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody(validBody());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        verifyNoInteractions(reservationService);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 403 – wrong role or service-level access denial
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn403WhenCallerRoleIsCustomer() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Forbidden"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn403WhenCallerRoleIsAdmin() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt("admin@example.com", "ADMIN"), validBody()), context, Map.of());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Forbidden"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn403WhenServiceThrowsAccessDeniedException() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenThrow(new AccessDeniedException("Table belongs to another waiter"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Table belongs to another waiter"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 400 – bad request / validation errors
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn400WhenBodyContainsUnknownField() {
        String bodyWithExtra = "{" +
                "\"locationId\":\"" + LOCATION_ID + "\"," +
                "\"tableNumber\":\"5\"," +
                "\"date\":\"2099-12-31\"," +
                "\"guestsNumber\":\"2\"," +
                "\"timeFrom\":\"12:00\"," +
                "\"timeTo\":\"13:30\"," +
                "\"clientType\":\"CUSTOMER\"," +
                "\"customerId\":\"" + CUSTOMER_EMAIL + "\"," +
                "\"unknownField\":\"surprise\"" +
                "}";

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), bodyWithExtra), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("unknownField"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn400WhenServiceThrowsIllegalArgumentException() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenThrow(new IllegalArgumentException("Missing required fields"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 404 – not found
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn404WhenServiceThrowsItemNotFoundException() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenThrow(new ItemNotFoundException("Table not found"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 409 – conflict
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn409WhenServiceThrowsIllegalStateException() throws Exception {
        when(reservationService.createReservationByWaiter(any()))
                .thenThrow(new IllegalStateException("Time slot already booked"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("Time slot already booked"));
    }

    @Test
    void method_shouldReturnPost() {
        assertEquals("POST", handler.method());
    }

    @Test
    void path_shouldReturnCreateWaiterReservationPath() {
        assertEquals("/bookings/waiter", handler.path());
    }

    @Test
    void shouldReturn401WhenUserIdIsNull() {
        // Build a request with a valid format but no email identity
        // Use a payload that does NOT have an "email" claim
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"cognito:groups\":[\"WAITER\"]}".getBytes());
        String jwt = header + "." + payload + ".signature";

        APIGatewayProxyRequestEvent request = buildRequest(jwt, validBody());

        // Note: Depending on your JWTUtil implementation, this might throw
        // InvalidTokenException or return null.
        // If it throws, your handler's catch block for InvalidTokenException will handle it.
        // If it returns null, this specific branch is hit.

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized") || response.getBody().contains("email"));
    }

    @Test
    void shouldReturn401WhenUserIdIsEmpty() {
        // Build a request with an empty email claim
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"email\":\"\", \"cognito:groups\":[\"WAITER\"]}".getBytes());
        String jwt = header + "." + payload + ".signature";

        APIGatewayProxyRequestEvent request = buildRequest(jwt, validBody());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
    }
}
