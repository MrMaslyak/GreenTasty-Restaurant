package com.restaurantbackendapp.service;

import jakarta.inject.Inject;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.model.*;

public class ReservationSchedulerService {

    private final SchedulerClient schedulerClient;

    // Hardcoding your Account ID based on your previous logs.
    // You can also move these to Environment Variables later!
    private static final String ACCOUNT_ID = "864899830479";
    private static final String REGION = System.getenv("REGION") != null ? System.getenv("REGION") : "eu-north-1";

    // The ARN of the Target Lambda we are creating
    private static final String TARGET_LAMBDA_ARN = "arn:aws:lambda:" + REGION + ":" + ACCOUNT_ID + ":function:reservation-status-checker";
    // The ARN of the IAM Role that gives Scheduler permission to invoke the Lambda
    private static final String ROLE_ARN = "arn:aws:iam::" + ACCOUNT_ID + ":role/scheduler-trigger-role";

    @Inject
    public ReservationSchedulerService(SchedulerClient schedulerClient) {
        this.schedulerClient = schedulerClient;
    }

    public void scheduleAnalyticsTrigger(String reservationId, String endTime) {
        scheduleAnalyticsTriggerUtil(reservationId, endTime);
    }

    public void scheduleAnalyticsTrigger(String reservationId, String date, String endTime) {
        scheduleAnalyticsTriggerUtil(reservationId, date + "T" + endTime);
    }

    private void scheduleAnalyticsTriggerUtil(String reservationId, String endTime) {
        String scheduleName = "ReservationFinished-" + reservationId;

        // Safely format the time for EventBridge (requires yyyy-MM-ddTHH:mm:ss)
        String formattedTime = endTime;

        // If the string is longer than 19 (e.g. has a 'Z' or milliseconds), trim it
        if (formattedTime.length() > 19) {
            formattedTime = formattedTime.substring(0, 19);
        }
        // If the string is missing seconds (e.g. "2026-03-25T10:45"), append them
        else if (formattedTime.length() == 16) {
            formattedTime += ":00";
        }

        Target target = Target.builder()
                .arn(TARGET_LAMBDA_ARN)
                .roleArn(ROLE_ARN)
                .input("{\"reservationId\": \"" + reservationId + "\"}")
                .build();

        CreateScheduleRequest request = CreateScheduleRequest.builder()
                .name(scheduleName)
                .scheduleExpression("at(" + formattedTime + ")")
                .target(target)
                .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                .build();

        try {
            schedulerClient.createSchedule(request);
            System.out.println("Created schedule: " + scheduleName + " for " + formattedTime);
        } catch (ConflictException e) {
            System.out.println("Schedule already exists. Updating to new time...");

            UpdateScheduleRequest updateRequest = UpdateScheduleRequest.builder()
                    .name(scheduleName)
                    .scheduleExpression("at(" + formattedTime + ")")
                    .target(target)
                    .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                    .build();

            schedulerClient.updateSchedule(updateRequest);
        }
    }

    /**
     * Deletes a schedule (used when a customer cancels their reservation).
     */
    public void deleteSchedule(String reservationId) {
        String scheduleName = "ReservationFinished-" + reservationId;
        try {
            schedulerClient.deleteSchedule(DeleteScheduleRequest.builder().name(scheduleName).build());
            System.out.println("Successfully deleted schedule: " + scheduleName);
        } catch (ResourceNotFoundException e) {
            // Ignore if it doesn't exist
            System.out.println("Schedule " + scheduleName + " not found, nothing to delete.");
        }
    }
}
