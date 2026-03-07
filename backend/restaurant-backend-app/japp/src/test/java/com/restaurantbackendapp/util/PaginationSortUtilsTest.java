package com.restaurantbackendapp.util;

import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.SortObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaginationSortUtils Tests")
public class PaginationSortUtilsTest {

    // ========== SORTING TESTS ==========

    @Test
    @DisplayName("Should sort feedbacks by rate in descending order")
    void testSortByRateDescending() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 1, "Comment 3", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb4", 4, "Comment 4", "User 4", "avatar4.jpg", "2026-03-04", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("rate,desc");

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert
        assertEquals(5, feedbacks.get(0).rate());
        assertEquals(4, feedbacks.get(1).rate());
        assertEquals(3, feedbacks.get(2).rate());
        assertEquals(1, feedbacks.get(3).rate());
    }

    @Test
    @DisplayName("Should sort feedbacks by rate in ascending order")
    void testSortByRateAscending() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 1, "Comment 3", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb4", 4, "Comment 4", "User 4", "avatar4.jpg", "2026-03-04", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("rate,asc");

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert
        assertEquals(1, feedbacks.get(0).rate());
        assertEquals(3, feedbacks.get(1).rate());
        assertEquals(4, feedbacks.get(2).rate());
        assertEquals(5, feedbacks.get(3).rate());
    }

    @Test
    @DisplayName("Should sort feedbacks by date in ascending order")
    void testSortByDateAscending() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 5, "Comment 1", "User 1", "avatar1.jpg", "2026-03-05", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 4, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 3, "Comment 3", "User 3", "avatar3.jpg", "2026-03-08", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb4", 2, "Comment 4", "User 4", "avatar4.jpg", "2026-03-01", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("date,asc");

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert
        assertEquals("2026-03-01", feedbacks.get(0).date());
        assertEquals("2026-03-02", feedbacks.get(1).date());
        assertEquals("2026-03-05", feedbacks.get(2).date());
        assertEquals("2026-03-08", feedbacks.get(3).date());
    }

    @Test
    @DisplayName("Should sort feedbacks by date in descending order")
    void testSortByDateDescending() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 5, "Comment 1", "User 1", "avatar1.jpg", "2026-03-05", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 4, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 3, "Comment 3", "User 3", "avatar3.jpg", "2026-03-08", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb4", 2, "Comment 4", "User 4", "avatar4.jpg", "2026-03-01", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("date,desc");

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert
        assertEquals("2026-03-08", feedbacks.get(0).date());
        assertEquals("2026-03-05", feedbacks.get(1).date());
        assertEquals("2026-03-02", feedbacks.get(2).date());
        assertEquals("2026-03-01", feedbacks.get(3).date());
    }

    @Test
    @DisplayName("Should apply multi-level sorting (rate desc, then date asc)")
    void testMultiLevelSorting() {
        // Arrange - create items with same rates but different dates
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 5, "Comment 1", "User 1", "avatar1.jpg", "2026-03-05", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 4, "Comment 3", "User 3", "avatar3.jpg", "2026-03-08", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb4", 5, "Comment 4", "User 4", "avatar4.jpg", "2026-03-01", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("rate,desc", "date,asc");

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert
        // All rate 5 items come first, sorted by date asc
        assertEquals(5, feedbacks.get(0).rate());
        assertEquals("2026-03-01", feedbacks.get(0).date());
        assertEquals(5, feedbacks.get(1).rate());
        assertEquals("2026-03-02", feedbacks.get(1).date());
        assertEquals(5, feedbacks.get(2).rate());
        assertEquals("2026-03-05", feedbacks.get(2).date());
        // Then rate 4
        assertEquals(4, feedbacks.get(3).rate());
    }

    @Test
    @DisplayName("Should handle null sortParams (no sorting)")
    void testNullSortParams() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 1, "Comment 3", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE")
        ));
        List<FeedbackByLocationResponse> originalOrder = new ArrayList<>(feedbacks);

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, null);

        // Assert - should remain in original order
        assertEquals(originalOrder, feedbacks);
    }

    @Test
    @DisplayName("Should handle empty sortParams (no sorting)")
    void testEmptySortParams() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE")
        ));
        List<FeedbackByLocationResponse> originalOrder = new ArrayList<>(feedbacks);

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, new ArrayList<>());

        // Assert
        assertEquals(originalOrder, feedbacks);
    }

    @Test
    @DisplayName("Should ignore case in sort parameter property names")
    void testSortParameterCaseInsensitive() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 1, "Comment 3", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("RATE,DESC"); // Uppercase

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert
        assertEquals(5, feedbacks.get(0).rate());
        assertEquals(3, feedbacks.get(1).rate());
        assertEquals(1, feedbacks.get(2).rate());
    }

    @Test
    @DisplayName("Should handle single sort parameter without direction (default ascending)")
    void testSortParameterWithoutDirection() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 1, "Comment 3", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE")
        ));
        List<String> sortParams = List.of("rate"); // No direction specified

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert - should sort ascending by default
        assertEquals(1, feedbacks.get(0).rate());
        assertEquals(3, feedbacks.get(1).rate());
        assertEquals(5, feedbacks.get(2).rate());
    }

    @Test
    @DisplayName("Should ignore unknown sort fields")
    void testIgnoreUnknownSortField() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>(List.of(
            new FeedbackByLocationResponse("fb1", 3, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Comment 2", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 1, "Comment 3", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE")
        ));
        List<FeedbackByLocationResponse> originalOrder = new ArrayList<>(feedbacks);
        List<String> sortParams = List.of("unknownField,desc");

        // Act
        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        // Assert - should remain in original order since field is unknown
        assertEquals(originalOrder, feedbacks);
    }

    // ========== PAGINATION TESTS ==========

    @Test
    @DisplayName("Should extract first page correctly")
    void testGetFirstPage() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(25);
        int page = 0;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(10, result.size());
        assertEquals("fb1", result.get(0).id());
        assertEquals("fb10", result.get(9).id());
    }

    @Test
    @DisplayName("Should extract second page correctly")
    void testGetSecondPage() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(25);
        int page = 1;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(10, result.size());
        assertEquals("fb11", result.get(0).id());
        assertEquals("fb20", result.get(9).id());
    }

    @Test
    @DisplayName("Should extract last page with partial elements")
    void testGetLastPagePartial() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(25);
        int page = 2;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(5, result.size()); // Only 5 items on last page
        assertEquals("fb21", result.get(0).id());
        assertEquals("fb25", result.get(4).id());
    }

    @Test
    @DisplayName("Should return empty list when page is beyond available data")
    void testGetPageBeyondAvailable() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(10);
        int page = 100;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(0, result.size());
    }

    @Test
    @DisplayName("Should handle single element list")
    void testGetPageSingleElement() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(1);
        int page = 0;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(1, result.size());
        assertEquals("fb1", result.get(0).id());
    }

    @Test
    @DisplayName("Should handle page size equal to list size")
    void testGetPageSizeEqualsListSize() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(10);
        int page = 0;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(10, result.size());
        assertEquals(feedbacks, result);
    }

    @Test
    @DisplayName("Should handle page size larger than list size")
    void testGetPageSizeLargerThanList() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = createMockFeedbacks(5);
        int page = 0;
        int size = 100;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(5, result.size());
        assertEquals(feedbacks, result);
    }

    @Test
    @DisplayName("Should handle empty list")
    void testGetPageEmptyList() {
        // Arrange
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>();
        int page = 0;
        int size = 10;

        // Act
        List<FeedbackByLocationResponse> result = PaginationSortUtils.getPage(feedbacks, page, size);

        // Assert
        assertEquals(0, result.size());
    }

    // ========== SORT OBJECT PARSING TESTS ==========

    @Test
    @DisplayName("Should parse single sort parameter correctly")
    void testParseSortObjects_SingleParameter() {
        // Arrange
        List<String> sortParams = List.of("rate,desc");

        // Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(sortParams);

        // Assert
        assertEquals(1, result.size());
        assertEquals("rate", result.get(0).property());
        assertEquals("DESC", result.get(0).direction());
        assertFalse(result.get(0).ascending());
    }

    @Test
    @DisplayName("Should parse multiple sort parameters correctly")
    void testParseSortObjects_MultipleParameters() {
        // Arrange
        List<String> sortParams = List.of("rate,desc", "date,asc");

        // Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(sortParams);

        // Assert
        assertEquals(2, result.size());
        assertEquals("rate", result.get(0).property());
        assertEquals("DESC", result.get(0).direction());
        assertFalse(result.get(0).ascending());
        assertEquals("date", result.get(1).property());
        assertEquals("ASC", result.get(1).direction());
        assertTrue(result.get(1).ascending());
    }

    @Test
    @DisplayName("Should handle sort parameter without direction (defaults to ASC)")
    void testParseSortObjects_NoDirection() {
        // Arrange
        List<String> sortParams = List.of("rate");

        // Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(sortParams);

        // Assert
        assertEquals(1, result.size());
        assertEquals("rate", result.get(0).property());
        assertEquals("ASC", result.get(0).direction());
        assertTrue(result.get(0).ascending());
    }

    @Test
    @DisplayName("Should handle null sortParams")
    void testParseSortObjects_Null() {
        // Arrange & Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(null);

        // Assert
        assertEquals(0, result.size());
    }

    @Test
    @DisplayName("Should handle empty sortParams")
    void testParseSortObjects_Empty() {
        // Arrange & Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(new ArrayList<>());

        // Assert
        assertEquals(0, result.size());
    }

    @Test
    @DisplayName("Should handle case insensitive direction parameter")
    void testParseSortObjects_CaseInsensitiveDirection() {
        // Arrange
        List<String> sortParams = List.of("rate,DESC", "date,AsC");

        // Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(sortParams);

        // Assert
        assertEquals(2, result.size());
        assertEquals("DESC", result.get(0).direction());
        assertEquals("ASC", result.get(1).direction());
    }

    @Test
    @DisplayName("Should trim whitespace in sort parameters")
    void testParseSortObjects_WhitespaceHandling() {
        // Arrange
        List<String> sortParams = List.of(" rate , desc ", " date , asc ");

        // Act
        List<SortObject> result = PaginationSortUtils.parseSortObjects(sortParams);

        // Assert
        assertEquals(2, result.size());
        assertEquals("rate", result.get(0).property());
        assertEquals("DESC", result.get(0).direction());
        assertEquals("date", result.get(1).property());
        assertEquals("ASC", result.get(1).direction());
    }

    // ========== HELPER METHODS ==========

    private List<FeedbackByLocationResponse> createMockFeedbacks(int count) {
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            feedbacks.add(new FeedbackByLocationResponse(
                "fb" + i,
                (i % 5) + 1,
                "Comment " + i,
                "User " + i,
                "avatar" + i + ".jpg",
                "2026-03-0" + ((i % 9) + 1),
                "CUISINE_EXPERIENCE"
            ));
        }
        return feedbacks;
    }
}

