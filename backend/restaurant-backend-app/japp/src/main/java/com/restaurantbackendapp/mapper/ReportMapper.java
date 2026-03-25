package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class ReportMapper {

    private ReportMapper() {
    }

    public static Map<String, AttributeValue> toAttributeValue(Report report) {
        Map<String, AttributeValue> item = new HashMap<>();

        item.put("locationId", DynamoDbMapper.str(report.locationId()));
        item.put("timestamp", DynamoDbMapper.str(report.timestamp().format(DateTimeFormatter.ISO_DATE_TIME)));
        item.put("waiterId", DynamoDbMapper.str(report.waiterId()));
        item.put("waiterName", DynamoDbMapper.str(report.waiterName()));
        item.put("reportType", DynamoDbMapper.str(report.reportType().name()));

        if (report.orderSum() != null) {
            item.put("orderSum", DynamoDbMapper.num(String.valueOf(report.orderSum())));
        }
        if (report.feedbackRating() != null) {
            item.put("feedbackRating", DynamoDbMapper.num(String.valueOf(report.feedbackRating())));
        }
        if (report.reservationDuration() != null) {
            item.put("reservationDuration", DynamoDbMapper.num(String.valueOf(report.reservationDuration())));
        }

        return item;
    }

    public static Report fromAttributeValue(Map<String, AttributeValue> item) {
        String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
        String timestampStr = DynamoDbAttributeHelper.getStringOrEmpty(item, "timestamp");
        timestampStr = timestampStr.replace("Z", "");
        LocalDateTime timestamp = LocalDateTime.parse(timestampStr, DateTimeFormatter.ISO_DATE_TIME);
        String waiterId = DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterId");
        String waiterName = DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterName");
        String reportTypeStr = DynamoDbAttributeHelper.getStringOrEmpty(item, "reportType");
        ReportType reportType = ReportType.valueOf(reportTypeStr);

        Double orderSum = DynamoDbAttributeHelper.getDoubleOrNull(item, "orderSum");
        Integer feedbackRating = DynamoDbAttributeHelper.getIntegerOrNull(item, "feedbackRating");
        Integer reservationDuration = DynamoDbAttributeHelper.getIntegerOrNull(item, "reservationDuration");

        return new Report(locationId, timestamp, waiterId, waiterName, reportType, orderSum, feedbackRating, reservationDuration);
    }
}

