package com.restaurantbackendapp.model.validator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FeedbacksListValidator Tests")
public class FeedbacksListValidatorTest {

    // ========== FEEDBACK TYPE VALIDATION TESTS ==========

    @Test
    @DisplayName("Should validate CUISINE_EXPERIENCE type as valid")
    void testValidCuisineExperienceType() {
        // Arrange & Act & Assert
        assertTrue(FeedbacksListValidator.isValidFeedbackType("CUISINE_EXPERIENCE"));
    }

    @Test
    @DisplayName("Should validate SERVICE_QUALITY type as valid")
    void testValidServiceQualityType() {
        // Arrange & Act & Assert
        assertTrue(FeedbacksListValidator.isValidFeedbackType("SERVICE_QUALITY"));
    }

    @Test
    @DisplayName("Should reject invalid feedback type")
    void testInvalidFeedbackType() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType("INVALID_TYPE"));
    }

    @Test
    @DisplayName("Should reject null feedback type")
    void testNullFeedbackType() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType(null));
    }

    @Test
    @DisplayName("Should reject empty feedback type")
    void testEmptyFeedbackType() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType(""));
    }

    @Test
    @DisplayName("Should reject lowercase feedback type")
    void testLowercaseFeedbackType() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType("cuisine_experience"));
        assertFalse(FeedbacksListValidator.isValidFeedbackType("service_quality"));
    }

    @Test
    @DisplayName("Should reject mixed case feedback type")
    void testMixedCaseFeedbackType() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType("Cuisine_Experience"));
        assertFalse(FeedbacksListValidator.isValidFeedbackType("Service_Quality"));
    }

    @Test
    @DisplayName("Should reject feedback type with extra whitespace")
    void testFeedbackTypeWithWhitespace() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType(" CUISINE_EXPERIENCE"));
        assertFalse(FeedbacksListValidator.isValidFeedbackType("CUISINE_EXPERIENCE "));
        assertFalse(FeedbacksListValidator.isValidFeedbackType(" CUISINE_EXPERIENCE "));
    }

    @Test
    @DisplayName("Should reject similar but incorrect feedback type")
    void testSimilarButIncorrectFeedbackType() {
        // Arrange & Act & Assert
        assertFalse(FeedbacksListValidator.isValidFeedbackType("CUISINE_EXPERIENCES")); // plural
        assertFalse(FeedbacksListValidator.isValidFeedbackType("SERVICE_QUALITIES")); // plural
        assertFalse(FeedbacksListValidator.isValidFeedbackType("CUISINE_EXPERIENEC")); // typo
    }

    // ========== PAGE PARSING TESTS ==========

    @Test
    @DisplayName("Should parse valid page parameter")
    void testParseValidPage() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "5");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(5, result);
    }

    @Test
    @DisplayName("Should default to 0 when page parameter is missing")
    void testParsePageMissing() {
        // Arrange
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("size", "20"); // Other params present

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should default to 0 when queryParams is null")
    void testParsePageNullParams() {
        // Arrange & Act
        int result = FeedbacksListValidator.parsePage(null);

        // Assert
        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should default to 0 when page parameter is invalid number")
    void testParsePageInvalidNumber() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "not-a-number");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should default to 0 when page parameter is negative")
    void testParsePageNegative() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "-5");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result); // Negative values are clamped to 0
    }

    @Test
    @DisplayName("Should default to 0 when page parameter is empty string")
    void testParsePageEmptyString() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should parse page parameter 0")
    void testParsePageZero() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "0");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should parse large page number")
    void testParseLargePageNumber() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "1000");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(1000, result);
    }

    @Test
    @DisplayName("Should parse page parameter with decimal (truncate)")
    void testParsePageDecimal() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "5.7");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result); // Invalid format, defaults to 0
    }

    // ========== SIZE PARSING TESTS ==========

    @Test
    @DisplayName("Should parse valid size parameter")
    void testParseValidSize() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "50");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(50, result);
    }

    @Test
    @DisplayName("Should default to 20 when size parameter is missing")
    void testParseSizeMissing() {
        // Arrange
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("page", "0"); // Other params present

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result);
    }

    @Test
    @DisplayName("Should default to 20 when queryParams is null")
    void testParseSizeNullParams() {
        // Arrange & Act
        int result = FeedbacksListValidator.parseSize(null);

        // Assert
        assertEquals(20, result);
    }

    @Test
    @DisplayName("Should default to 20 when size parameter is invalid number")
    void testParseSizeInvalidNumber() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "not-a-number");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result);
    }

    @Test
    @DisplayName("Should default to 20 when size parameter is negative")
    void testParseSizeNegative() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "-10");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result); // Negative values default to 20
    }

    @Test
    @DisplayName("Should default to 20 when size parameter is zero")
    void testParseSizeZero() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "0");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result); // Zero defaults to 20
    }

    @Test
    @DisplayName("Should default to 20 when size parameter is empty string")
    void testParseSizeEmptyString() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result);
    }

    @Test
    @DisplayName("Should parse size parameter 1")
    void testParseSizeOne() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "1");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(1, result);
    }

    @Test
    @DisplayName("Should parse size parameter 20 (default)")
    void testParseSizeTwenty() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "20");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result);
    }

    @Test
    @DisplayName("Should parse large size number")
    void testParseLargeSize() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "1000");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(1000, result);
    }

    @Test
    @DisplayName("Should parse size parameter with decimal (truncate)")
    void testParseSizeDecimal() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "50.7");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result); // Invalid format, defaults to 20
    }

    // ========== COMBINED PARAMETER PARSING TESTS ==========

    @Test
    @DisplayName("Should parse both page and size parameters correctly")
    void testParseBothParameters() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "3", "size", "25");

        // Act
        int page = FeedbacksListValidator.parsePage(queryParams);
        int size = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(3, page);
        assertEquals(25, size);
    }

    @Test
    @DisplayName("Should handle parameters with extra whitespace")
    void testParseParametersWithWhitespace() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "  5  ", "size", "  30  ");

        // Act
        int page = FeedbacksListValidator.parsePage(queryParams);
        int size = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(0, page); // Whitespace makes it invalid
        assertEquals(20, size); // Whitespace makes it invalid
    }

    @Test
    @DisplayName("Should handle empty queryParams map")
    void testParseEmptyQueryParamsMap() {
        // Arrange
        Map<String, String> queryParams = new HashMap<>();

        // Act
        int page = FeedbacksListValidator.parsePage(queryParams);
        int size = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(0, page);
        assertEquals(20, size);
    }

    // ========== EDGE CASE TESTS ==========

    @Test
    @DisplayName("Should handle maximum Integer value for page")
    void testParseMaxInteger() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", String.valueOf(Integer.MAX_VALUE));

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(Integer.MAX_VALUE, result);
    }

    @Test
    @DisplayName("Should handle maximum Integer value for size")
    void testParseSizeMaxInteger() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", String.valueOf(Integer.MAX_VALUE));

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(Integer.MAX_VALUE, result);
    }

    @Test
    @DisplayName("Should handle minimum Integer value for page (clamped to 0)")
    void testParseMinInteger() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", String.valueOf(Integer.MIN_VALUE));

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result); // Negative values clamped to 0
    }

    @Test
    @DisplayName("Should handle minimum Integer value for size (defaults to 20)")
    void testParseSizeMinInteger() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", String.valueOf(Integer.MIN_VALUE));

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result); // Negative values default to 20
    }

    @Test
    @DisplayName("Should handle scientific notation in page parameter")
    void testParsePageScientificNotation() {
        // Arrange
        Map<String, String> queryParams = Map.of("page", "1e5");

        // Act
        int result = FeedbacksListValidator.parsePage(queryParams);

        // Assert
        assertEquals(0, result); // Invalid format
    }

    @Test
    @DisplayName("Should handle scientific notation in size parameter")
    void testParseSizeScientificNotation() {
        // Arrange
        Map<String, String> queryParams = Map.of("size", "1e5");

        // Act
        int result = FeedbacksListValidator.parseSize(queryParams);

        // Assert
        assertEquals(20, result); // Invalid format
    }
}

