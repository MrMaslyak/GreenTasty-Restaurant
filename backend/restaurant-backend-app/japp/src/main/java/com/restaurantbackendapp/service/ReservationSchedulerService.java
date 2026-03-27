package com.restaurantbackendapp.service;

import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import jakarta.inject.Inject;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.model.*;

@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "REGION", value = "${region}"),
        @EnvironmentVariable(key = "ACCOUNT_ID", value = "${account_id}"),
})
public class ReservationSchedulerService {

    private final SchedulerClient schedulerClient;
    private final String targetLambdaArn;
    private final String roleArn;

    @Inject
    public ReservationSchedulerService(SchedulerClient schedulerClient) {
        this.schedulerClient = schedulerClient;
        this.targetLambdaArn = System.getenv("TARGET_LAMBDA_ARN");
        this.roleArn = System.getenv("SCHEDULER_ROLE_ARN");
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
                .arn(targetLambdaArn)
                .roleArn(roleArn)
                .input("{\"reservationId\": \"" + reservationId + "\"}")
                .build();

        CreateScheduleRequest request = CreateScheduleRequest.builder()
                .name(scheduleName)
                .scheduleExpression("at(" + formattedTime + ")")
                .scheduleExpressionTimezone("Europe/Kyiv")
                .target(target)
                .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                .actionAfterCompletion(ActionAfterCompletion.DELETE)
                .build();

        try {
            schedulerClient.createSchedule(request);
            System.out.println("Created schedule: " + scheduleName + " for " + formattedTime);
        } catch (ConflictException e) {
            System.out.println("Schedule already exists. Updating to new time...");

            UpdateScheduleRequest updateRequest = UpdateScheduleRequest.builder()
                    .name(scheduleName)
                    .scheduleExpression("at(" + formattedTime + ")")
                    .scheduleExpressionTimezone("Europe/Kyiv")
                    .target(target)
                    .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                    .actionAfterCompletion(ActionAfterCompletion.DELETE)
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
