package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.query.TableAvailabilityQuery;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.TableRepository;
import com.restaurantbackendapp.util.AvailabilityScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TableServiceTest {

    @Mock
    private TableRepository tableRepository;

    @Mock
    private LocationRepository locationRepository;

    @Mock
    private ReservationRepository reservationRepository;

    private TableService tableService;

    @BeforeEach
    void setUp() {
        tableService = new TableService(tableRepository, locationRepository, reservationRepository);
    }

    @Test
    void shouldReturnAllTablesWhenNoFiltersProvided() {
        var table1 = new RestaurantTable("table-1", "loc-1", 2, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-1", 6, 2, "w-2");

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2));
        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(reservationRepository.findTakenSlots("table-1", LocalDate.now().toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-2", LocalDate.now().toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
        assertTrue(response.stream().anyMatch(t -> t.tableId().equals(table1.tableId)));
        assertTrue(response.stream().anyMatch(t -> t.tableId().equals(table2.tableId)));
        assertFalse(response.get(0).availableSlots().isEmpty());
        assertFalse(response.get(1).availableSlots().isEmpty());
    }

    @Test
    void shouldApplyGuestsFilterWithoutLocationId() {
        var table2 = new RestaurantTable("table-2", "loc-1", 4, 2, "w-2");
        var table3 = new RestaurantTable("table-3", "loc-1", 6, 3, "w-3");

        lenient().when(tableRepository.findByCapacity(4)).thenReturn(List.of(table2, table3));
        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(reservationRepository.findTakenSlots("table-2", LocalDate.now().toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-3", LocalDate.now().toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, 4, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
        assertTrue(response.stream().noneMatch(t -> t.tableId().equals("table-1")));
        assertTrue(response.stream().anyMatch(t -> t.tableId().equals("table-2")));
        assertTrue(response.stream().anyMatch(t -> t.tableId().equals("table-3")));
    }

    @Test
    void shouldApplyCombinedLocationGuestsDateAndTimeFilters() {
        LocalDate date = LocalDate.now().plusDays(1);
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-1", 6, 2, "w-2");

        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(tableRepository.findByLocationIdAndCapacity("loc-1", 4)).thenReturn(List.of(table1, table2));
        when(reservationRepository.findTakenSlots("table-1", date.toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-2", date.toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery("loc-1", 4, date, LocalTime.of(12, 0), null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
        assertTrue(response.stream().allMatch(t -> t.locationId().equals("loc-1")));
        assertTrue(response.stream().allMatch(t -> t.locationAddress().equals("Main Street")));
    }

    @Test
    void shouldKeepTableWhenReservationDoesNotOverlapRequestedSlot() {
        LocalDate date = LocalDate.now().plusDays(1);
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var interval = new AvailabilityScheduler.Interval(660, 840); // 11:00-14:00

        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(tableRepository.findByLocationIdAndCapacity("loc-1", null)).thenReturn(List.of(table1));
        when(reservationRepository.findTakenSlots("table-1", date.toString())).thenReturn(new ArrayList<>(List.of(interval)));

        var query = new TableAvailabilityQuery("loc-1", null, date, LocalTime.of(12, 0), null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(1, response.size());
        assertFalse(response.get(0).availableSlots().isEmpty());
    }

    @Test
    void shouldFilterByEntireWorkingDayWhenOnlyDateIsProvided() {
        LocalDate date = LocalDate.of(2026, 1, 5);
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-1", 4, 2, "w-2");
        var table3 = new RestaurantTable("table-3", "loc-1", 4, 3, "w-3");

        // table-1 has full-day reservation
        var fullDayInterval = new AvailabilityScheduler.Interval(600, 1320); // 10:00-22:00

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2, table3));
        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(reservationRepository.findTakenSlots("table-1", date.toString())).thenReturn(new ArrayList<>(List.of(fullDayInterval)));
        when(reservationRepository.findTakenSlots("table-2", date.toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-3", date.toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, date, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
        assertTrue(response.stream().noneMatch(t -> t.tableId().equals("table-1")));
        assertTrue(response.stream().anyMatch(t -> t.tableId().equals("table-2")));
        assertTrue(response.stream().anyMatch(t -> t.tableId().equals("table-3")));
    }

    @Test
    void shouldIgnoreLocationWithMissingLocationData() {
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1));
        when(locationRepository.getLocationById("loc-1")).thenReturn(null);
        when(reservationRepository.findTakenSlots("table-1", LocalDate.now().toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(1, response.size());
        assertNull(response.get(0).locationAddress());
        assertNull(response.get(0).locationImgUrl());
    }

    @Test
    void shouldReturnEmptyWhenLocationDoesNotExist() {
        when(locationRepository.getLocationById("missing-loc")).thenReturn(null);

        var query = new TableAvailabilityQuery("missing-loc", null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertTrue(response.isEmpty());
    }

    @Test
    void shouldReturnAllWhenLocationIsBlank() {
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-2", 3, 1, "w-2");

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2));
        var query = new TableAvailabilityQuery("", null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
    }

    @Test
    void shouldHandleNullTakenSlotsFromRepository() {
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1));
        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(reservationRepository.findTakenSlots("table-1", LocalDate.now().toString())).thenReturn(null);

        var query = new TableAvailabilityQuery(null, null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(1, response.size());
        assertFalse(response.get(0).availableSlots().isEmpty());
    }

    @Test
    void shouldUseCachedLocationForSameLocation() {
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-1", 6, 2, "w-2");
        var location = new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5);

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2));
        when(locationRepository.getLocationById("loc-1")).thenReturn(location);
        when(reservationRepository.findTakenSlots("table-1", LocalDate.now().toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-2", LocalDate.now().toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
        assertTrue(response.stream().allMatch(t -> t.locationAddress().equals("Main Street")));
        // Verify we are calling the repository only once
        verify(locationRepository, times(1)).getLocationById(any());
    }

    @Test
    void shouldNotUseCachedLocationForDifferentLocations() {
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-2", 6, 2, "w-2");
        var location1 = new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5);
        var location2 = new LocationResponse("loc-2", "Main Street", "description", 123, 0.9, "https://img", 4.5);

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2));
        when(locationRepository.getLocationById("loc-1")).thenReturn(location1);
        when(locationRepository.getLocationById("loc-2")).thenReturn(location2);
        when(reservationRepository.findTakenSlots("table-1", LocalDate.now().toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-2", LocalDate.now().toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(2, response.size());
        assertTrue(response.stream().allMatch(t -> t.locationAddress().equals("Main Street")));
        // Verify we are calling the repository twice
        verify(locationRepository, times(2)).getLocationById(any());
    }

    @Test
    void shouldSortTablesByIdAscending() {
        var table1 = new RestaurantTable("table-z", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-a", "loc-1", 6, 2, "w-2");
        var table3 = new RestaurantTable("table-m", "loc-1", 6, 3, "w-3");

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2, table3));
        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(reservationRepository.findTakenSlots("table-z", LocalDate.now().toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-a", LocalDate.now().toString())).thenReturn(new ArrayList<>());
        when(reservationRepository.findTakenSlots("table-m", LocalDate.now().toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, null, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals("table-a", response.get(0).tableId());
        assertEquals("table-m", response.get(1).tableId());
        assertEquals("table-z", response.get(2).tableId());
    }

    @Test
    void shouldExcludeTablesWithNoAvailableSlots() {
        LocalDate date = LocalDate.now();
        var table1 = new RestaurantTable("table-1", "loc-1", 4, 1, "w-1");
        var table2 = new RestaurantTable("table-2", "loc-1", 6, 2, "w-2");
        var fullDayInterval = new AvailabilityScheduler.Interval(600, 1320); // Full day booked

        when(tableRepository.findByCapacity(null)).thenReturn(List.of(table1, table2));
        when(locationRepository.getLocationById("loc-1")).thenReturn(
                new LocationResponse("loc-1", "Main Street", "description", 123, 0.9, "https://img", 4.5)
        );
        when(reservationRepository.findTakenSlots("table-1", date.toString())).thenReturn(new ArrayList<>(List.of(fullDayInterval)));
        when(reservationRepository.findTakenSlots("table-2", date.toString())).thenReturn(new ArrayList<>());

        var query = new TableAvailabilityQuery(null, null, date, null, null);
        List<TableResponse> response = tableService.getAvailableTables(query);

        assertEquals(1, response.size());
        assertEquals("table-2", response.get(0).tableId());
    }
}
