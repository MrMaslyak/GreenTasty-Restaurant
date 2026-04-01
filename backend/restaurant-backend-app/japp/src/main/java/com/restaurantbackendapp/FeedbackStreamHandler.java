package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.DynamodbEvent;
import com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.service.AnalyticsPayloadBuilder;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.DynamoDbTriggerEventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.Map;
import java.util.Optional;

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

    private final AnalyticsPayloadBuilder payloadBuilder;
    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final String queueUrl;

    public FeedbackStreamHandler() {

        LambdaComponent component = DaggerLambdaComponent.create();
        this.payloadBuilder = new AnalyticsPayloadBuilder(
                component.reservationRepository(),
                component.orderRepository(),
                component.feedbackRepository()
        );
        this.objectMapper = new ObjectMapper();
        String regionStr = System.getenv("REGION") != null ? System.getenv("REGION") : "eu-north-1";
        this.sqsClient = SqsClient.builder().region(Region.of(regionStr)).build();
        String queueName = System.getenv("QUEUE_NAME") != null ? System.getenv("QUEUE_NAME") : "reservation-finished-queue";
        this.queueUrl = sqsClient.getQueueUrl(b -> b.queueName(queueName)).queueUrl();
    }

    FeedbackStreamHandler(AnalyticsPayloadBuilder payloadBuilder, SqsClient sqsClient, ObjectMapper objectMapper, String queueUrl) {
        this.payloadBuilder = payloadBuilder;
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.queueUrl = queueUrl;
    }

    @Override
    public Void handleRequest(DynamodbEvent dynamodbEvent, Context context) {

        for (DynamodbEvent.DynamodbStreamRecord record : dynamodbEvent.getRecords()) {
            String eventName = record.getEventName();

            if ("INSERT".equals(eventName) || "MODIFY".equals(eventName)) {
                try {
                    Map<String, AttributeValue> newImage = record.getDynamodb().getNewImage();
                    AttributeValue resIdVal = newImage.get("reservationId");
                    String reservationId = (resIdVal != null) ? resIdVal.getS() : null;

                    if (reservationId == null) {
                        context.getLogger().log("Skipping record: reservationId is null");
                        continue;
                    }

                    Optional<ReservationAnalyticsPayload> optionalPayload = payloadBuilder.buildPayload(reservationId);

                    if (optionalPayload.isPresent()) {
                        String jsonBody = objectMapper.writeValueAsString(optionalPayload.get());

                        sqsClient.sendMessage(SendMessageRequest.builder()
                                .queueUrl(queueUrl)
                                .messageBody(jsonBody)
                                .build());

                        context.getLogger().log("Successfully routed full Feedback Payload to SQS for reservation: " + reservationId);
                    } else {
                        context.getLogger().log("Warning: Received feedback for non-existent reservation: " + reservationId);
                    }
                } catch (Exception e) {
                    context.getLogger().log("Error processing stream record: " + e.getMessage());
                }
            }
        }
        return null;
    }
}
