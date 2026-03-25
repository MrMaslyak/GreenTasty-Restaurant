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

    private final ReservationRepository reservationRepository;
    private final FeedbackRepository feedbackRepository;
    private final OrderRepository orderRepository;
    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final String queueName;

    public ReservationStatusChecker() {
        // 1. Initialize Dagger
        LambdaComponent component = DaggerLambdaComponent.create();

        this.reservationRepository = component.reservationRepository();
        this.feedbackRepository = component.feedbackRepository();
        this.orderRepository = component.orderRepository();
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
            // 1. Fetch the Optional reservation state from DynamoDB
            Optional<Reservation> optionalReservation = reservationRepository.findById(reservationId);

            // 2. Validate it exists
            if (optionalReservation.isPresent()) {
                Reservation reservation = optionalReservation.get();

                // 3. Check if it was canceled
                if (ReservationStatus.CANCELED != reservation.status) {

                    List<FeedbackInformation> feedbacks = feedbackRepository.getFeedbacksByReservationId(reservationId);
                    List<Double> orderPrices = orderRepository.getOrderTotalsByReservationId(reservationId);
                    Double totalAmount = orderPrices.stream().mapToDouble(Double::doubleValue).sum();

                    ReservationAnalyticsPayload aggregationPayload = new ReservationAnalyticsPayload(
                            reservation,
                            feedbacks,
                            totalAmount,
                            orderPrices.size()
                    );

                    String payload = objectMapper.writeValueAsString(aggregationPayload);

                    // 4. Get the dynamic Queue URL from AWS using the Queue Name
                    String queueUrl = sqsClient.getQueueUrl(GetQueueUrlRequest.builder()
                                    .queueName(queueName)
                                    .build())
                            .queueUrl();

                    // 6. Send to SQS
                    sqsClient.sendMessage(SendMessageRequest.builder()
                            .queueUrl(queueUrl)
                            .messageBody(payload)
                            .build());

                    context.getLogger().log("SUCCESS: Analytics data sent to SQS for reservation: " + reservationId);
                } else {
                    context.getLogger().log("SKIP: Reservation " + reservationId + " is CANCELED.");
                }
            } else {
                context.getLogger().log("SKIP: Reservation " + reservationId + " does not exist in DB.");
            }
        } catch (Exception e) {
            context.getLogger().log("ERROR: Failed to process reservation " + reservationId + ". Reason: " + e.getMessage());
        }

        return null;
    }
}
