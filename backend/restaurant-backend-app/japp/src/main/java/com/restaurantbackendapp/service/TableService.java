package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.query.TableAvailabilityQuery;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.TableRepository;
import com.restaurantbackendapp.util.AvailabilityScheduler;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static com.restaurantbackendapp.util.RestaurantConstants.START_OF_WORK_MIN;

public class TableService {

    private final TableRepository tableRepository;
    private final LocationRepository locationRepository;
    private final ReservationRepository reservationRepository;

    @Inject
    public TableService(
            TableRepository tableRepository,
            LocationRepository locationRepository,
            ReservationRepository reservationRepository
    ) {
        this.tableRepository = tableRepository;
        this.locationRepository = locationRepository;
        this.reservationRepository = reservationRepository;
    }

    public List<TableResponse> getAvailableTables(TableAvailabilityQuery query) {
        List<TableResponse> tables;

        if (query.locationId() != null && !query.locationId().isEmpty()) {
            // Scenario 1 — user take location
            tables = getTablesByLocation(
                    query.locationId(),
                    query.date(),
                    query.from(),
                    query.guests()
            );
        } else {
            // Scenario 2 — all tables without filters
            tables = getAllTablesWithSlots(
                    query.guests(),
                    query.date(),
                    query.from()
            );
        }

        tables.sort(Comparator.comparing(t -> t.tableId() != null ? t.tableId() : ""));
        return tables;
    }

    // ex getTablesByLocationDateAndCapacity()
    private List<TableResponse> getTablesByLocation(
            String locationId, LocalDate date, LocalTime timeFrom, Integer guests) {

        LocationResponse location = locationRepository.getLocationById(locationId);
        if (location == null) {
            return Collections.emptyList();
        }

        List<RestaurantTable> tables = tableRepository.findByLocationIdAndCapacity(locationId, guests);

        String dateStr = date != null ? date.toString() : LocalDate.now().toString();

        List<TableResponse> result = new ArrayList<>();
        for (RestaurantTable table : tables) {
            List<String> availableSlots = getAvailableTimeslots(table.tableId, dateStr, timeFrom);

            if (!availableSlots.isEmpty()) {
                result.add(new TableResponse(
                        table.tableId,
                        table.tableNumber,
                        locationId,
                        location.address(),
                        location.imageUrl(),
                        table.capacity,
                        availableSlots
                ));
            }
        }

        return result;
    }

    // ex getAllTables() + populateAvailableTimeslots()
    private List<TableResponse> getAllTablesWithSlots(
            Integer guests, LocalDate date, LocalTime timeFrom) {

        List<RestaurantTable> tables = tableRepository.findByCapacity(guests);

        Map<String, LocationResponse> locationCache = new HashMap<>();

        String dateStr = date != null ? date.toString() : LocalDate.now().toString();

        List<TableResponse> result = new ArrayList<>();
        for (RestaurantTable table : tables) {

            LocationResponse location = locationCache.computeIfAbsent(
                    table.locationId,
                    locationRepository::getLocationById
            );

            String locationAddress = location != null ? location.address() : null;
            String locationImgUrl = location != null ? location.imageUrl() : null;

            List<String> availableSlots = getAvailableTimeslots(table.tableId, dateStr, timeFrom);

            if (!availableSlots.isEmpty()) {
                result.add(new TableResponse(
                        table.tableId,
                        table.tableNumber,
                        table.locationId,
                        locationAddress,
                        locationImgUrl,
                        table.capacity,
                        availableSlots
                ));
            }
        }

        return result;
    }

    // ex getAvailableTimeslots()
    private List<String> getAvailableTimeslots(String tableId, String date, LocalTime timeFrom) {
        List<AvailabilityScheduler.Interval> takenSlots = reservationRepository.findTakenSlots(tableId, date);
        if (takenSlots == null) {
            takenSlots = new ArrayList<>();
        } else {
            takenSlots = new ArrayList<>(takenSlots);
        }
        takenSlots.sort(null);

        int requestedTime = timeFrom != null
                ? timeFrom.getHour() * 60 + timeFrom.getMinute()
                : START_OF_WORK_MIN;

        var availableIntervals = AvailabilityScheduler.getDynamicAvailableSlots(requestedTime, takenSlots);

        List<String> formattedSlots = new ArrayList<>();
        for (var interval : availableIntervals) {
            formattedSlots.add(interval.toString());
        }

        return formattedSlots;
    }
}