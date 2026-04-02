package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import jakarta.inject.Inject;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.model.*;

import java.util.List;

@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "REGION", value = "${region}"),
        @EnvironmentVariable(key = "ACCOUNT_ID", value = "${account_id}"),
})
public class ReservationSchedulerService {

    private static final String TIMEZONE = "Europe/Kyiv";
    private static final String FINISHED_PREFIX = "ReservationFinished-";
    private static final String STARTED_PREFIX = "ReservationStarted-";
    private static final String ENDED_PREFIX = "ReservationEnded-";

    private final SchedulerClient schedulerClient;
    private final String targetLambdaArn;
    private final String roleArn;

    @Inject
    public ReservationSchedulerService(SchedulerClient schedulerClient) {
        this.schedulerClient = schedulerClient;
        this.targetLambdaArn = System.getenv("TARGET_LAMBDA_ARN");
        this.roleArn = System.getenv("SCHEDULER_ROLE_ARN");
    }

    public void scheduleReservationLifecycle(String reservationId, String date, String startTime, String endTime) {
        scheduleStatusTrigger(reservationId, date + "T" + startTime, ReservationStatus.IN_PROGRESS, STARTED_PREFIX);
        scheduleStatusTrigger(reservationId, date + "T" + endTime, ReservationStatus.SERVICE_PROVIDED, ENDED_PREFIX);
        scheduleAnalyticsTrigger(reservationId, date, endTime);
    }

    public void scheduleAnalyticsTrigger(String reservationId, String date, String endTime) {
        String payload = "{\"reservationId\": \"" + escapeJson(reservationId) + "\"}";
        scheduleTrigger(FINISHED_PREFIX + reservationId, date + "T" + endTime, payload);
    }

    private void scheduleStatusTrigger(String reservationId, String dateTime, ReservationStatus status, String prefix) {
        String payload = "{\"reservationId\": \"" + escapeJson(reservationId) + "\", " +
                "\"targetStatus\": \"" + status.name() + "\"}";
        scheduleTrigger(prefix + reservationId, dateTime, payload);
    }

    private void scheduleTrigger(String scheduleName, String time, String payload) {
        String formattedTime = normalizeEventBridgeTime(time);

        Target target = Target.builder()
                .arn(targetLambdaArn)
                .roleArn(roleArn)
                .input(payload)
                .build();

        CreateScheduleRequest request = CreateScheduleRequest.builder()
                .name(scheduleName)
                .scheduleExpression("at(" + formattedTime + ")")
                .scheduleExpressionTimezone(TIMEZONE)
                .target(target)
                .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                .actionAfterCompletion(ActionAfterCompletion.DELETE)
                .build();

        try {
            schedulerClient.createSchedule(request);
            System.out.println("Created schedule: " + scheduleName + " for " + formattedTime);
        } catch (ConflictException e) {
            UpdateScheduleRequest updateRequest = UpdateScheduleRequest.builder()
                    .name(scheduleName)
                    .scheduleExpression("at(" + formattedTime + ")")
                    .scheduleExpressionTimezone(TIMEZONE)
                    .target(target)
                    .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                    .actionAfterCompletion(ActionAfterCompletion.DELETE)
                    .build();

            schedulerClient.updateSchedule(updateRequest);
        }
    }

    private String normalizeEventBridgeTime(String time) {
        String formattedTime = time;

        // EventBridge 'at' expression requires yyyy-MM-ddTHH:mm:ss.
        if (formattedTime.length() > 19) {
            formattedTime = formattedTime.substring(0, 19);
        } else if (formattedTime.length() == 16) {
            formattedTime += ":00";
        }

        return formattedTime;
    }

    /**
     * Deletes all reservation lifecycle schedules (used when reservation is canceled).
     */
    public void deleteSchedule(String reservationId) {
        List<String> scheduleNames = List.of(
                FINISHED_PREFIX + reservationId,
                STARTED_PREFIX + reservationId,
                ENDED_PREFIX + reservationId
        );

        for (String scheduleName : scheduleNames) {
            try {
                schedulerClient.deleteSchedule(DeleteScheduleRequest.builder().name(scheduleName).build());
                System.out.println("Successfully deleted schedule: " + scheduleName);
            } catch (ResourceNotFoundException e) {
                System.out.println("Schedule " + scheduleName + " not found, nothing to delete.");
            }
        }
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
