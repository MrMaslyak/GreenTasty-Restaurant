package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.DynamodbEvent;
import com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.DynamoDbTriggerEventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.List;
import java.util.Map;

@LambdaHandler(
        lambdaName = "feedback-stream-handler",
        roleName = "api-handler-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        runtime = DeploymentRuntime.JAVA17,
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@DynamoDbTriggerEventSource(
        targetTable = "dev-Feedback",
        batchSize = 10
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "QUEUE_NAME", value = "reservation-finished-queue"),
        @EnvironmentVariable(key = "REGION", value = "${region}")
})
public class FeedbackStreamHandler implements RequestHandler<DynamodbEvent, Void> {

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final String queueUrl;

    public FeedbackStreamHandler() {
        this.objectMapper = new ObjectMapper();

        String regionStr = System.getenv("REGION") != null ? System.getenv("REGION") : "eu-north-1";
        this.sqsClient = SqsClient.builder().region(Region.of(regionStr)).build();

        String queueName = System.getenv("QUEUE_NAME") != null ? System.getenv("QUEUE_NAME") : "reservation-finished-queue";
        this.queueUrl = sqsClient.getQueueUrl(b -> b.queueName(queueName)).queueUrl();
    }

    @Override
    public Void handleRequest(DynamodbEvent dynamodbEvent, Context context) {

        for (DynamodbEvent.DynamodbStreamRecord record : dynamodbEvent.getRecords()) {
            String eventName = record.getEventName();

            if ("INSERT".equals(eventName) || "MODIFY".equals(eventName)) {
                try {
                    Map<String, AttributeValue> newImage = record.getDynamodb().getNewImage();

                    String reservationId = getSafeString(newImage, "reservationId");
                    if (reservationId == null) {
                        context.getLogger().log("Skipping record: reservationId is null");
                        continue;
                    }

                    Reservation minimalReservation = new Reservation();
                    minimalReservation.reservationId = reservationId;

                    // Safely parse the Enum
                    String typeString = getSafeString(newImage, "feedbackType"); // Ensure this matches your DB column name
                    FeedbackType type = typeString != null ? FeedbackType.valueOf(typeString) : null;

                    // Extract using safe DynamoDB helpers
                    FeedbackInformation feedbackInfo = new FeedbackInformation(
                            getSafeString(newImage, "feedbackId"),
                            getSafeString(newImage, "comment"),
                            getSafeString(newImage, "createdAt"),
                            getSafeString(newImage, "firstName"),
                            getSafeBoolean(newImage, "isAnonymous"),
                            getSafeBoolean(newImage, "isModerated"),
                            getSafeString(newImage, "lastName"),
                            getSafeString(newImage, "locationId"),
                            getSafeInteger(newImage, "rating"),
                            type
                    );

                    // 4. Build the final payload matching the ReservationStatusChecker contract
                    ReservationAnalyticsPayload payload = new ReservationAnalyticsPayload(
                            minimalReservation,
                            List.of(feedbackInfo),
                            null,
                            null
                    );

                    // Convert to JSON and send to SQS
                    String jsonBody = objectMapper.writeValueAsString(payload);

                    // Send to SQS
                    sqsClient.sendMessage(SendMessageRequest.builder()
                            .queueUrl(queueUrl)
                            .messageBody(jsonBody)
                            .build());

                    context.getLogger().log("Successfully routed Feedback Payload to SQS for reservation: " + reservationId);

                } catch (Exception e) {
                    context.getLogger().log("Error processing stream record: " + e.getMessage());
                }
            }
        }
        return null;
    }

    private String getSafeString(Map<String, AttributeValue> map, String key) {
        AttributeValue val = map.get(key);
        return (val != null && val.getS() != null) ? val.getS() : null;
    }

    private Boolean getSafeBoolean(Map<String, AttributeValue> map, String key) {
        AttributeValue val = map.get(key);
        return (val != null && val.getBOOL() != null) ? val.getBOOL() : false; // Default to false if null
    }

    private Integer getSafeInteger(Map<String, AttributeValue> map, String key) {
        AttributeValue val = map.get(key);
        if (val != null && val.getN() != null) {
            try {
                return Integer.parseInt(val.getN());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
