package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.enums.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDB;

    private ReservationRepository reservationRepository;

    @BeforeEach
    void setUp() {
        reservationRepository = new ReservationRepository("test", dynamoDB);
    }

    @Test
    void hasConflictCreationShouldReturnTrueWhenTimeIntervalsOverlap() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "12:30", "13:30");

        assertTrue(conflict);
    }

    @Test
    void hasConflictCreationShouldHonorCleaningBuffer() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "13:14", "14:00");

        assertTrue(conflict);
    }

    @Test
    void hasConflictCreationShouldReturnFalseWhenRequestedStartEqualsCleaningBoundary() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "13:15", "14:00");

        assertFalse(conflict);
    }

    @Test
    void hasConflictCreationShouldIgnoreMalformedStoredDateTimes() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(List.of(
                        reservationItem("res-1", "bad-date", "2026-03-19T13:00:00Z"),
                        reservationItem("res-2", "2026-03-19T12:00:00Z", "bad-date")
                ))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "12:15", "12:45");

        assertFalse(conflict);
    }

    @Test
    void hasConflictCreationShouldReturnFalseWhenScanFails() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenThrow(RuntimeException.class);

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "12:15", "12:45");

        assertFalse(conflict);
    }

    @Test
    void hasConflictCreationShouldReturnFalseWhenRequestedDateTimeIsInvalid() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "not-a-date", "bad-time", "12:45");

        assertFalse(conflict);
    }

    private static Map<String, AttributeValue> reservationItem(String reservationId, String startTime, String endTime) {
        return Map.of(
                "reservationId", AttributeValue.builder().s(reservationId).build(),
                "startTime", AttributeValue.builder().s(startTime).build(),
                "endTime", AttributeValue.builder().s(endTime).build(),
                "status", AttributeValue.builder().s(ReservationStatus.RESERVED.toString()).build()
        );
    }
}
