package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.models.s3.S3EventNotification;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.repository.ReportRepository;
import com.restaurantbackendapp.repository.UserRepository;
import com.restaurantbackendapp.service.S3Service;
import com.restaurantbackendapp.service.SesService;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.S3EventSource;
import com.syndicate.deployment.annotations.events.SqsTriggerEventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;

import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

@LambdaHandler(
        lambdaName = "reports-handler",
        roleName = "api-handler-role",
        isPublishVersion = true,
        runtime = DeploymentRuntime.JAVA17,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@SqsTriggerEventSource(
        targetQueue = "reservation-finished-queue",
        batchSize = 10
)
@S3EventSource(
        targetBucket = "${tm5-images-bucket}",
        events = {"s3:ObjectCreated:*"}
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "REGION", value = "${region}"),
        @EnvironmentVariable(key = "TABLE_PREFIX", value = "dev"),
        @EnvironmentVariable(key = "MANAGER_EMAIL", value = "${manager_email}"),
        @EnvironmentVariable(key = "SES_SENDER_EMAIL", value = "${ses_sender_email}"),
        @EnvironmentVariable(key = "S3_BUCKET_IMAGE_NAME", value = "${tm5-images-bucket}")
})

public class ReportsHandler implements RequestHandler<Object, Void> {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final S3Service s3Service;
    private final SesService sesService;

    public ReportsHandler() {
        this(DaggerLambdaComponent.create());
    }

    private ReportsHandler(LambdaComponent component) {
        this(
                component.reportRepository(),
                component.userRepository(),
                component.objectMapper(),
                component.getS3Service(),
                component.getSesService()
        );
    }

    ReportsHandler(ReportRepository reportRepository, UserRepository userRepository,
                   ObjectMapper objectMapper, S3Service s3Service, SesService sesService) {
        this.reportRepository = reportRepository;
        this.userRepository   = userRepository;
        this.objectMapper     = objectMapper;
        this.s3Service        = s3Service;
        this.sesService       = sesService;
    }

    @Override
    public Void handleRequest(Object event, Context context) {
        String json;
        try {
            json = objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            context.getLogger().log("ERROR: Cannot serialize event: " + e.getMessage());
            return null;
        }

        if (json.contains("\"eventSource\":\"aws:sqs\"")) {
            SQSEvent sqsEvent = parseEvent(json, SQSEvent.class, context);
            if (sqsEvent != null) handleSqsEvent(sqsEvent, context);

        } else if (json.contains("\"eventSource\":\"aws:s3\"")) {
            try {
                Map<String, Object> raw = objectMapper.readValue(json, Map.class);
                List<Map<String, Object>> records = (List<Map<String, Object>>) raw.get("Records");
                if (records != null) {
                    Map<String, byte[]> reports = new HashMap<>();
                    for (Map<String, Object> record : records) {
                        Map<String, Object> s3 = (Map<String, Object>) record.get("s3");
                        Map<String, Object> object = (Map<String, Object>) s3.get("object");
                        String key = (String) object.get("key");
                        try {
                            key = java.net.URLDecoder.decode(key, "UTF-8");
                        } catch (Exception e) {
                            context.getLogger().log("WARN: Could not decode key: " + key);
                        }
                        if (!key.startsWith("reports/") ||
                                (!key.endsWith(".xlsx") && !key.endsWith(".pdf") && !key.endsWith(".csv"))) {
                            context.getLogger().log("Skipping non-report file: " + key);
                            continue;
                        }
                        try {
                            byte[] reportBytes = s3Service.downloadFromS3(key);
                            reports.put(key, reportBytes);
                        } catch (Exception e) {
                            context.getLogger().log("ERROR downloading " + key + ": " + e.getMessage());
                        }
                    }
                    if (!reports.isEmpty()) {
                        String managerEmail = System.getenv("MANAGER_EMAIL");
                        sesService.sendReportEmail(managerEmail, reports);
                        context.getLogger().log("Sent " + reports.size() + " reports to: " + managerEmail);
                    }
                }
            } catch (Exception e) {
                context.getLogger().log("ERROR: Cannot parse S3 event: " + e.getMessage());
            }
        } else {
            context.getLogger().log("SKIP: Unknown event type");
        }

        return null;
    }

    private void handleSqsEvent(SQSEvent event, Context context) {
        int recordsCount = event != null && event.getRecords() != null ? event.getRecords().size() : 0;
        context.getLogger().log("ReportsHandler triggered with " + recordsCount + " records");

        if (event == null || event.getRecords() == null || event.getRecords().isEmpty()) {
            return;
        }

        List<Report> reportsToPersist = new ArrayList<>();
        int processedMessages = 0;

        for (var message : event.getRecords()) {
            try {
                ReservationAnalyticsPayload payload = objectMapper.readValue(message.getBody(), ReservationAnalyticsPayload.class);
                if (payload == null || payload.reservation() == null) {
                    context.getLogger().log("SKIP: Missing reservation analytics payload in message " + message.getMessageId());
                    continue;
                }

                ReportPair reports = toReports(payload);
                reportsToPersist.add(reports.reservationReport());
                reportsToPersist.add(reports.orderReport());
                processedMessages++;
            } catch (Exception e) {
                context.getLogger().log("ERROR: Failed to process analytics message " + message.getMessageId() + ". Reason: " + e.getClass().getName() + " " + e.getMessage());
            }
        }

        if (reportsToPersist.isEmpty()) {
            return;
        }

        try {
            reportRepository.saveBatch(reportsToPersist);
            context.getLogger().log("SUCCESS: Saved " + reportsToPersist.size() + " reports from " + processedMessages + " messages");
        } catch (Exception e) {
            context.getLogger().log("ERROR: Failed to batch save reports. Reason: " + e.getClass().getName() + " " + e.getMessage());
        }
    }


    private ReportPair toReports(ReservationAnalyticsPayload payload) {
        Reservation reservation = payload.reservation();
        LocalDateTime timestamp = resolveTimestamp(reservation);
        String waiterName = resolveWaiterName(reservation.waiterId);

        var reservationReport = new Report(
                reservation.locationId,
                timestamp,
                reservation.waiterId,
                waiterName,
                ReportType.RESERVATION,
                null,
                resolveFeedbackRating(payload.feedbacks(), ReportType.RESERVATION),
                resolveReservationDuration(reservation)
        );
        var orderReport = new Report(
                reservation.locationId,
                timestamp,
                reservation.waiterId,
                waiterName,
                ReportType.ORDER,
                payload.totalOrdersAmount(),
                resolveFeedbackRating(payload.feedbacks(), ReportType.ORDER),
                null
        );
        return new ReportPair(reservationReport, orderReport);
    }

    private record ReportPair(Report reservationReport, Report orderReport) {
    }

    private Integer resolveFeedbackRating(List<FeedbackInformation> feedbacks, ReportType reportType) {
        if (feedbacks == null) {
            return null;
        }

        FeedbackType targetType = reportType == ReportType.ORDER
                ? FeedbackType.CUISINE_EXPERIENCE
                : FeedbackType.SERVICE_QUALITY;

        return feedbacks.stream()
                .filter(Objects::nonNull)
                .filter(feedback -> targetType == feedback.type())
                .map(FeedbackInformation::rating)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private Integer resolveReservationDuration(Reservation reservation) {
        Optional<LocalDateTime> startTime = parseDateTime(reservation.startTime);
        Optional<LocalDateTime> endTime = parseDateTime(reservation.endTime);
        if (startTime.isEmpty() || endTime.isEmpty()) {
            return null;
        }

        long minutes = Duration.between(startTime.get(), endTime.get()).toMinutes();
        if (minutes < 0 || minutes > Integer.MAX_VALUE) {
            return null;
        }
        return (int) minutes;
    }

    private LocalDateTime resolveTimestamp(Reservation reservation) {
        return parseDateTime(reservation.endTime)
                .or(() -> parseDateTime(reservation.startTime))
                .orElseGet(LocalDateTime::now);
    }

    private Optional<LocalDateTime> parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }

        try {
            return Optional.of(OffsetDateTime.parse(value).toLocalDateTime());
        } catch (DateTimeParseException ignored) {
            // fall through to local date-time parsing
        }

        try {
            return Optional.of(LocalDateTime.parse(value, DateTimeFormatter.ISO_DATE_TIME));
        } catch (DateTimeParseException ignored) {
            return Optional.empty();
        }
    }

    /**
     * Queries the user repository and returns waiter's real name.
     *
     * @param waiterId waiterId to look up
     * @return Waiters first name and last name if they are present, waiterId otherwise
     */
    private String resolveWaiterName(String waiterId) {
        if (waiterId == null || waiterId.isBlank()) {
            return "";
        }

        return userRepository.findById(waiterId)
                .map(this::formatWaiterName)
                .filter(name -> !name.isBlank())
                .orElse(waiterId);
    }

    private String formatWaiterName(User user) {
        String firstName = user.firstName() == null ? "" : user.firstName().trim();
        String lastName = user.lastName() == null ? "" : user.lastName().trim();
        return (firstName + " " + lastName).trim();
    }

    private <T> T parseEvent(String json, Class<T> clazz, Context context) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            context.getLogger().log("ERROR: Cannot parse event as " + clazz.getSimpleName() + ": " + e.getMessage());
            return null;
        }
    }
}

