package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.CreateClientReservationHandler;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateClientReservationHandlerTest {

    @Mock
    private ReservationService reservationService;
    @Mock private Context context;
    @Mock private LambdaLogger logger;

    private CreateClientReservationHandler handler;
    private ObjectMapper objectMapper;

    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String WAITER_EMAIL   = "waiter@example.com";
    private static final String LOCATION_ID    = "loc-1";
    private static final String TABLE_ID       = "table-1";
    private static final String RESERVATION_ID = "res-111";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        // FAIL_ON_UNKNOWN_PROPERTIES enables the UnrecognizedPropertyException path in the handler
        objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        handler = new CreateClientReservationHandler(objectMapper, reservationService);
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    /**
     * Builds a minimal 3-part JWT whose payload contains {email, cognito:groups}.
     * JWTUtil.extractEmail reads "email"; JWTUtil.extractRole reads "cognito:groups[0]".
     */
    private String buildJwt(String email, String role) {
        String header  = Base64.getUrlEncoder().withoutPadding()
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
                "\"timeTo\":\"13:30\"" +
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
    void shouldReturn200WhenCustomerCreatesReservationSuccessfully() throws Exception {
        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), any()))
                .thenReturn(stubResponse());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void shouldReturnAllReservationFieldsInResponseBody() throws Exception {
        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), any()))
                .thenReturn(stubResponse());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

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
    void shouldPassExtractedCustomerEmailToService() throws Exception {
        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), any()))
                .thenReturn(stubResponse());

        handler.handle(buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

        verify(reservationService).createReservationByCustomer(eq(CUSTOMER_EMAIL), any());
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
        // JWT has role but no "email" claim
        String header  = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"cognito:groups\":[\"CUSTOMER\"]}".getBytes());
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
        // JWT has email but no "cognito:groups" claim
        String header  = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + CUSTOMER_EMAIL + "\"}").getBytes());
        String jwt = header + "." + payload + ".signature";

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody(validBody());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        verifyNoInteractions(reservationService);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 403 – wrong role
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn403WhenCallerRoleIsWaiter() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(WAITER_EMAIL, "WAITER"), validBody()), context, Map.of());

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
                "\"unknownField\":\"surprise\"" +
                "}";

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), bodyWithExtra), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("unknownField"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn400WhenServiceThrowsIllegalArgumentException() throws Exception {
        when(reservationService.createReservationByCustomer(any(), any()))
                .thenThrow(new IllegalArgumentException("Missing required fields"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 404 – not found
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn404WhenServiceThrowsItemNotFoundException() throws Exception {
        when(reservationService.createReservationByCustomer(any(), any()))
                .thenThrow(new ItemNotFoundException("Table not found"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 409 – conflict
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    void shouldReturn409WhenServiceThrowsIllegalStateException() throws Exception {
        when(reservationService.createReservationByCustomer(any(), any()))
                .thenThrow(new IllegalStateException("Time slot already booked"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwt(CUSTOMER_EMAIL, "CUSTOMER"), validBody()), context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("Time slot already booked"));
    }
}
