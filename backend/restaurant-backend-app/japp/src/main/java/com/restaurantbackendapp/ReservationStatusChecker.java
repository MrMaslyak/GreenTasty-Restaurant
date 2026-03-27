package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.OrderRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.service.AnalyticsPayloadBuilder;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@LambdaHandler(
        lambdaName = "reservation-status-checker",
        roleName = "api-handler-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        runtime = DeploymentRuntime.JAVA17,
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "QUEUE_NAME", value = "reservation-finished-queue"),
        @EnvironmentVariable(key = "TABLE_NAME", value = "dev-Reservations"),
        @EnvironmentVariable(key = "REGION", value = "${region}")
})
public class ReservationStatusChecker implements RequestHandler<Map<String, Object>, Void> {

    private final AnalyticsPayloadBuilder payloadBuilder;
    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final String queueName;

    public ReservationStatusChecker() {
        // 1. Initialize Dagger
        LambdaComponent component = DaggerLambdaComponent.create();

        this.payloadBuilder = new AnalyticsPayloadBuilder(
                component.reservationRepository(),
                component.orderRepository(),
                component.feedbackRepository());
        this.sqsClient = component.sqsClient();
        this.objectMapper = component.objectMapper();

        this.queueName = System.getenv("QUEUE_NAME");
    }

    @Override
    public Void handleRequest(Map<String, Object> event, Context context) {
        context.getLogger().log("Lambda triggered by EventBridge Scheduler!");

        String reservationId = (String) event.get("reservationId");
        if (reservationId == null) {
            context.getLogger().log("ERROR: No reservationId found in event payload.");
            return null;
        }

        context.getLogger().log("Processing reservationId: " + reservationId);

        try {
            Optional<ReservationAnalyticsPayload> optionalPayload = payloadBuilder.buildPayload(reservationId);

            if (optionalPayload.isPresent()) {
                ReservationAnalyticsPayload payload = optionalPayload.get();

                // Check if canceled
                if (ReservationStatus.CANCELED == payload.reservation().status) {
                    context.getLogger().log("SKIP: Reservation " + reservationId + " is CANCELED.");
                    return null;
                }

                String jsonPayload = objectMapper.writeValueAsString(payload);
                String queueUrl = sqsClient.getQueueUrl(GetQueueUrlRequest.builder().queueName(queueName).build()).queueUrl();

                sqsClient.sendMessage(SendMessageRequest.builder()
                        .queueUrl(queueUrl)
                        .messageBody(jsonPayload)
                        .build());

                context.getLogger().log("SUCCESS: Analytics data sent to SQS for reservation: " + reservationId);
            } else {
                context.getLogger().log("SKIP: Reservation " + reservationId + " does not exist in DB.");
            }
        } catch (Exception e) {
            context.getLogger().log("ERROR: Failed to process reservation " + reservationId + ". Reason: " + e.getMessage());
        }

        return null;
    }
}
