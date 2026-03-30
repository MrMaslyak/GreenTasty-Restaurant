package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.pagination.sync.SdkIterable;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import software.amazon.awssdk.services.dynamodb.paginators.QueryIterable;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeedbackRepository Tests")
public class FeedbackRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDbClient;

    @Mock
    private QueryIterable queryIterable;

    private FeedbackRepository feedbackRepository;
    private static final String TABLE_PREFIX = "test-prefix";

    @BeforeEach
    void setUp() {
        feedbackRepository = new FeedbackRepository(dynamoDbClient, TABLE_PREFIX);
    }

    // ─── findById ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return feedback when findById finds an item")
    void shouldReturnFeedbackWhenFound() {
        Map<String, AttributeValue> itemMap = new java.util.HashMap<>();
        itemMap.put("feedbackId", AttributeValue.builder().s("fb-123").build());
        itemMap.put("reservationId", AttributeValue.builder().s("res-123").build());
        itemMap.put("locationId", AttributeValue.builder().s("loc-123").build());
        itemMap.put("type", AttributeValue.builder().s(FeedbackType.SERVICE_QUALITY.toString()).build());
        itemMap.put("rating", AttributeValue.builder().n("4").build());
        itemMap.put("comment", AttributeValue.builder().s("Great service").build());
        itemMap.put("firstName", AttributeValue.builder().s("John").build());

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(itemMap)
                        .build());

        Optional<Feedback> result = feedbackRepository.findById("fb-123");

        assertTrue(result.isPresent());
        assertEquals("fb-123", result.get().feedbackId());
        assertEquals("Great service", result.get().comment());

        ArgumentCaptor<GetItemRequest> captor = ArgumentCaptor.forClass(GetItemRequest.class);
        verify(dynamoDbClient).getItem(captor.capture());
        assertEquals(TABLE_PREFIX + "-Feedback", captor.getValue().tableName());
        assertEquals("fb-123", captor.getValue().key().get("feedbackId").s());
    }

    @Test
    @DisplayName("Should return empty optional when findById finds no item")
    void shouldReturnEmptyWhenFeedbackNotFound() {
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        Optional<Feedback> result = feedbackRepository.findById("missing-id");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should fetch location feedbacks successfully using QueryPaginator")
    void shouldFetchLocationFeedbacksSuccessfully() {
        List<Map<String, AttributeValue>> items = List.of(
                createLocationFeedbackItem("fb1", "Excellent", 5, "John", "avatar.jpg")
        );
        when(queryIterable.items()).thenReturn(items::iterator);
        when(dynamoDbClient.queryPaginator(any(QueryRequest.class))).thenReturn(queryIterable);

        List<FeedbackByLocationResponse> result = feedbackRepository.getFeedbacksByLocationIdIndex("loc-123", FeedbackType.CUISINE_EXPERIENCE);

        assertEquals(1, result.size());
        FeedbackByLocationResponse feedback = result.get(0);

        assertEquals("fb1", feedback.id());
        assertEquals("Excellent", feedback.comment());
        assertEquals(5, feedback.rate());
        assertEquals("John", feedback.userName());
        assertEquals("avatar.jpg", feedback.userAvatarUrl());

        verify(dynamoDbClient, times(1)).queryPaginator(any(QueryRequest.class));
    }

    @Test
    @DisplayName("Should return empty list when no location feedbacks found")
    void shouldReturnEmptyListWhenNoLocationFeedbacks() {
        SdkIterable<Map<String, AttributeValue>> emptyIterable = Collections::emptyIterator;
        when(queryIterable.items()).thenReturn(emptyIterable);
        when(dynamoDbClient.queryPaginator(any(QueryRequest.class))).thenReturn(queryIterable);

        List<FeedbackByLocationResponse> result = feedbackRepository.getFeedbacksByLocationIdIndex("loc-123", FeedbackType.CUISINE_EXPERIENCE);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should build correct QueryRequest for location feedbacks")
    void shouldUseCorrectQueryParametersForLocationFeedbacks() {
        software.amazon.awssdk.core.pagination.sync.SdkIterable<Map<String, AttributeValue>> emptyIterable = Collections::emptyIterator;
        when(queryIterable.items()).thenReturn(emptyIterable);
        when(dynamoDbClient.queryPaginator(any(QueryRequest.class))).thenReturn(queryIterable);

        feedbackRepository.getFeedbacksByLocationIdIndex("loc-123", FeedbackType.CUISINE_EXPERIENCE);

        verify(dynamoDbClient).queryPaginator(argThat((QueryRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-Feedback") &&
                        "locationId-index".equals(req.indexName()) &&
                        req.keyConditionExpression().contains("locationId = :locId") &&
                        req.filterExpression().contains("#typ = :typeVal") &&
                        req.expressionAttributeNames().containsKey("#comment") &&
                        req.projectionExpression() != null &&
                        req.projectionExpression().contains("feedbackId")
        ));
    }

    @Test
    @DisplayName("Should propagate exception when DynamoDB fails on location fetch")
    void shouldPropagateDynamoDbExceptionOnLocationFetch() {
        when(dynamoDbClient.queryPaginator(any(QueryRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        assertThrows(RuntimeException.class, () ->
                feedbackRepository.getFeedbacksByLocationIdIndex("loc-123", FeedbackType.CUISINE_EXPERIENCE));
    }

    @Test
    @DisplayName("Should fetch reservation feedbacks successfully")
    void shouldFetchReservationFeedbacksSuccessfully() {
        List<Map<String, AttributeValue>> items = List.of(
                createReservationFeedbackItem("fb-res-1", "Great!", 5, "John", "Doe", true)
        );
        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(items).build());

        List<FeedbackInformation> result = feedbackRepository.getFeedbacksByReservationId("res-001");

        assertEquals(1, result.size());
        assertEquals("fb-res-1", result.get(0).feedbackId());
        assertEquals("Great!", result.get(0).comment());
        assertEquals(5, result.get(0).rating());
        assertEquals("John", result.get(0).firstName());
        assertEquals("Doe", result.get(0).lastName());
    }


    @Test
    @DisplayName("Should return empty list when no reservation feedbacks found")
    void shouldReturnEmptyListWhenNoReservationFeedbacks() {
        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        List<FeedbackInformation> result = feedbackRepository.getFeedbacksByReservationId("res-001");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Should build correct QueryRequest for reservation feedbacks")
    void shouldUseCorrectQueryParametersForReservationFeedbacks() {
        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        feedbackRepository.getFeedbacksByReservationId("res-001");

        verify(dynamoDbClient).query((QueryRequest) argThat((QueryRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-Feedback") &&
                        "reservationId-index".equals(req.indexName()) &&
                        req.keyConditionExpression().contains("reservationId = :reservationId") &&
                        req.expressionAttributeNames().containsKey("#comm") &&
                        req.expressionAttributeNames().containsKey("#rate")
        ));
    }

    @Test
    @DisplayName("Should propagate exception when DynamoDB fails on reservation fetch")
    void shouldPropagateDynamoDbExceptionOnReservationFetch() {
        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenThrow(new RuntimeException("DB error"));

        assertThrows(RuntimeException.class, () ->
                feedbackRepository.getFeedbacksByReservationId("res-001"));
    }

    @Test
    @DisplayName("Should save feedback with expected PutItemRequest")
    void shouldSaveFeedbackSuccessfully() {
        Feedback feedback = createFeedback();

        feedbackRepository.save(feedback);

        verify(dynamoDbClient, times(1)).putItem(any(PutItemRequest.class));
    }

    @Test
    @DisplayName("Should propagate exception when DynamoDB fails on save")
    void shouldPropagateDynamoDbExceptionOnSave() {
        doThrow(new RuntimeException("Save failed"))
                .when(dynamoDbClient)
                .putItem(any(PutItemRequest.class));

        assertThrows(RuntimeException.class, () -> feedbackRepository.save(createFeedback()));
    }

    // ─── update (3 arguments) ────────────────────────────────────────────────────

    @Test
    @DisplayName("Should update comment and rating with expected UpdateItemRequest")
    void shouldUpdate3ArgsSuccessfully() {
        LocalDateTime resultTime = feedbackRepository.update("fb-123", "New simple comment", 4);

        assertNotNull(resultTime);

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDbClient).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertEquals(TABLE_PREFIX + "-Feedback", request.tableName());
        assertEquals("SET #comment = :c, #rate = :r, updatedAt = :ua", request.updateExpression());
        assertEquals("attribute_exists(feedbackId)", request.conditionExpression());

        assertEquals("fb-123", request.key().get("feedbackId").s());
        assertEquals("New simple comment", request.expressionAttributeValues().get(":c").s());
        assertEquals("4", request.expressionAttributeValues().get(":r").n());
        assertEquals(resultTime.toString(), request.expressionAttributeValues().get(":ua").s());

        assertEquals("comment", request.expressionAttributeNames().get("#comment"));
        assertEquals("rating", request.expressionAttributeNames().get("#rate"));
    }

    @Test
    @DisplayName("Should throw exception when 3-args update targets missing feedback")
    void shouldThrowExceptionWhen3ArgsUpdateTargetsMissingFeedback() {
        doThrow(ConditionalCheckFailedException.class)
                .when(dynamoDbClient).updateItem(any(UpdateItemRequest.class));

        assertThrows(ConditionalCheckFailedException.class, () ->
                feedbackRepository.update("missing-fb", "comment", 3));
    }

    @Test
    @DisplayName("Should update feedback with expected UpdateItemRequest")
    void shouldUpdateFeedbackSuccessfully() {
        feedbackRepository.update(
                "fb-123",
                "Updated comment",
                5,
                "updated-avatar.jpg",
                "Jane",
                "Smith",
                true,
                FeedbackType.CUISINE_EXPERIENCE
        );

        verify(dynamoDbClient, times(1)).updateItem(any(UpdateItemRequest.class));
    }

    @Test
    @DisplayName("Should propagate exception when DynamoDB fails on update")
    void shouldPropagateDynamoDbExceptionOnUpdate() {
        doThrow(new RuntimeException("Update failed"))
                .when(dynamoDbClient)
                .updateItem(any(UpdateItemRequest.class));

        assertThrows(RuntimeException.class, () ->
                feedbackRepository.update("fb-123", "comment", 3, "avatar.jpg", "John", "Doe", false, FeedbackType.SERVICE_QUALITY));
    }

    private Map<String, AttributeValue> createLocationFeedbackItem(String id, String comment, int rating, String firstName, String avatarUrl) {
        return Map.of(
                "feedbackId", AttributeValue.builder().s(id).build(),
                "comment", AttributeValue.builder().s(comment).build(),
                "rating", AttributeValue.builder().n(String.valueOf(rating)).build(),
                "firstName", AttributeValue.builder().s(firstName).build(),
                "avatarUrl", AttributeValue.builder().s(avatarUrl).build(),
                "createdAt", AttributeValue.builder().s("2026-03-01").build(),
                "isAnonymous", AttributeValue.builder().bool(false).build()
        );
    }

    private Map<String, AttributeValue> createReservationFeedbackItem(String id, String comment, int rating, String firstName, String lastName, boolean isModerated) {
        return Map.of(
                "feedbackId", AttributeValue.builder().s(id).build(),
                "comment", AttributeValue.builder().s(comment).build(),
                "rating", AttributeValue.builder().n(String.valueOf(rating)).build(),
                "firstName", AttributeValue.builder().s(firstName).build(),
                "lastName", AttributeValue.builder().s(lastName).build(),
                "createdAt", AttributeValue.builder().s("2026-03-01").build(),
                "isAnonymous", AttributeValue.builder().bool(false).build(),
                "isModerated", AttributeValue.builder().bool(isModerated).build(),
                "locationId", AttributeValue.builder().s("loc-1").build(),
                "type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build()
        );
    }

    private Feedback createFeedback() {
        return new Feedback(
                "fb-123",
                "res-123",
                "loc-123",
                "avatar.jpg",
                FeedbackType.SERVICE_QUALITY,
                4,
                "Great service",
                "John",
                "Doe",
                true,
                false,
                "2026-03-01T10:00:00",
                "2026-03-01T10:00:00"
        );
    }
}

