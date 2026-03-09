package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DisplayName("FeedbackResponseMapper Tests")
@ExtendWith(MockitoExtension.class)
public class FeedbackResponseMapperTest {

    @Mock
    private S3Service s3Service;

    @Test
    @DisplayName("Should map DynamoDB item with all attributes to FeedbackByLocationResponse")
    void testMapCompleteItem() {

        when(s3Service.generateSignedUrl(any())).thenReturn("https://example.com/avatar.jpg");

        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb123").build());
        item.put("rating", AttributeValue.builder().n("5").build());
        item.put("comment", AttributeValue.builder().s("Excellent experience").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-07").build());
        item.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
        item.put("firstName", AttributeValue.builder().s("John Doe").build());
        item.put("avatarUrl", AttributeValue.builder().s("https://example.com/avatar.jpg").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("fb123", response.id());
        assertEquals(5, response.rate());
        assertEquals("Excellent experience", response.comment());
        assertEquals("2026-03-07", response.date());
        assertEquals("CUISINE_EXPERIENCE", response.type());
        assertEquals("John Doe", response.userName());
        assertEquals("https://example.com/avatar.jpg", response.userAvatarUrl());
    }

    @Test
    @DisplayName("Should map anonymous feedback correctly")
    void testMapAnonymousFeedback() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb456").build());
        item.put("rating", AttributeValue.builder().n("4").build());
        item.put("comment", AttributeValue.builder().s("Great service").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-06").build());
        item.put("type", AttributeValue.builder().s("SERVICE_QUALITY").build());
        item.put("isAnonymous", AttributeValue.builder().bool(true).build());
        // firstName and avatarUrl are not included for anonymous

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("fb456", response.id());
        assertEquals(4, response.rate());
        assertEquals("Great service", response.comment());
        assertEquals("Anonymous", response.userName());
        assertEquals("", response.userAvatarUrl());
    }

    @Test
    @DisplayName("Should handle missing rating attribute (defaults to 0)")
    void testMapMissingRating() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb789").build());
        item.put("comment", AttributeValue.builder().s("Comment without rating").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-05").build());
        item.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
        item.put("firstName", AttributeValue.builder().s("Jane Smith").build());
        item.put("avatarUrl", AttributeValue.builder().s("https://example.com/jane.jpg").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals(0, response.rate()); // Default value
    }

    @Test
    @DisplayName("Should handle missing comment attribute (defaults to empty string)")
    void testMapMissingComment() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb999").build());
        item.put("rating", AttributeValue.builder().n("3").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-04").build());
        item.put("type", AttributeValue.builder().s("SERVICE_QUALITY").build());
        item.put("firstName", AttributeValue.builder().s("Mike Wilson").build());
        item.put("avatarUrl", AttributeValue.builder().s("https://example.com/mike.jpg").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("", response.comment()); // Default empty string
    }

    @Test
    @DisplayName("Should handle missing firstName when isAnonymous is false")
    void testMapMissingFirstNameNonAnonymous() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb111").build());
        item.put("rating", AttributeValue.builder().n("2").build());
        item.put("comment", AttributeValue.builder().s("Not satisfied").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-03").build());
        item.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());
        // firstName is missing

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("", response.userName()); // Default empty string when missing
    }

    @Test
    @DisplayName("Should handle missing avatarUrl attribute")
    void testMapMissingAvatarUrl() {

        when(s3Service.generateSignedUrl(any())).thenReturn("");
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb222").build());
        item.put("rating", AttributeValue.builder().n("5").build());
        item.put("comment", AttributeValue.builder().s("Perfect!").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-02").build());
        item.put("type", AttributeValue.builder().s("SERVICE_QUALITY").build());
        item.put("firstName", AttributeValue.builder().s("Sarah Johnson").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());
        // avatarUrl is missing

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("", response.userAvatarUrl()); // Default empty string when missing
    }

    @Test
    @DisplayName("Should handle invalid rating format (non-numeric)")
    void testMapInvalidRatingFormat() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb333").build());
        item.put("rating", AttributeValue.builder().n("not-a-number").build()); // Invalid
        item.put("comment", AttributeValue.builder().s("Comment").build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-01").build());
        item.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
        item.put("firstName", AttributeValue.builder().s("Test User").build());
        item.put("avatarUrl", AttributeValue.builder().s("avatar.jpg").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals(0, response.rate()); // Should default to 0
    }

    @Test
    @DisplayName("Should handle isAnonymous attribute as null")
    void testMapNullIsAnonymousAttribute() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb444").build());
        item.put("rating", AttributeValue.builder().n("4").build());
        item.put("comment", AttributeValue.builder().s("Good").build());
        item.put("createdAt", AttributeValue.builder().s("2026-02-28").build());
        item.put("type", AttributeValue.builder().s("SERVICE_QUALITY").build());
        item.put("firstName", AttributeValue.builder().s("Alex Lee").build());
        item.put("avatarUrl", AttributeValue.builder().s("avatar.jpg").build());
        item.put("isAnonymous", AttributeValue.builder().bool(null).build()); // Null bool

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        // Should treat as false (not anonymous), use firstName
        assertEquals("Alex Lee", response.userName());
    }

    @Test
    @DisplayName("Should handle missing isAnonymous attribute")
    void testMapMissingIsAnonymousAttribute() {
        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb555").build());
        item.put("rating", AttributeValue.builder().n("3").build());
        item.put("comment", AttributeValue.builder().s("OK").build());
        item.put("createdAt", AttributeValue.builder().s("2026-02-27").build());
        item.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
        item.put("firstName", AttributeValue.builder().s("Emma Brown").build());
        item.put("avatarUrl", AttributeValue.builder().s("avatar.jpg").build());
        // isAnonymous is completely missing

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("Emma Brown", response.userName()); // Should use firstName
    }

    @Test
    @DisplayName("Should handle all missing optional attributes")
    void testMapMinimalItem() {

        when(s3Service.generateSignedUrl(any())).thenReturn("");

        // Arrange
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s("fb666").build());

        // Act
        FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

        // Assert
        assertEquals("fb666", response.id());
        assertEquals(0, response.rate());
        assertEquals("", response.comment());
        assertEquals("", response.userName());
        assertEquals("", response.userAvatarUrl());
        assertEquals("", response.date());
        assertEquals("", response.type());
    }

    @Test
    @DisplayName("Should correctly map integer rating values")
    void testMapVariousRatingValues() {
        // Test ratings from 1 to 5
        int[] ratings = {1, 2, 3, 4, 5};

        for (int expectedRating : ratings) {
            // Arrange
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("feedbackId", AttributeValue.builder().s("fb-" + expectedRating).build());
            item.put("rating", AttributeValue.builder().n(String.valueOf(expectedRating)).build());
            item.put("comment", AttributeValue.builder().s("Rating " + expectedRating).build());
            item.put("createdAt", AttributeValue.builder().s("2026-03-07").build());
            item.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
            item.put("firstName", AttributeValue.builder().s("User").build());
            item.put("avatarUrl", AttributeValue.builder().s("avatar.jpg").build());
            item.put("isAnonymous", AttributeValue.builder().bool(false).build());

            // Act
            FeedbackByLocationResponse response = FeedbackResponseMapper.fromDynamoItem(item, s3Service);

            // Assert
            assertEquals(expectedRating, response.rate());
        }
    }
}

