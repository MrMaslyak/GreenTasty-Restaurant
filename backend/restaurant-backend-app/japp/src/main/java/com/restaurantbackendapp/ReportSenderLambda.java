package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import com.amazonaws.services.lambda.runtime.events.models.s3.S3EventNotification;
import com.restaurantbackendapp.service.S3Service;
import com.restaurantbackendapp.service.SesService;
import com.syndicate.deployment.annotations.events.S3EventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;

import java.util.HashMap;
import java.util.Map;

@LambdaHandler(
        lambdaName = "reports-sender-email",
        roleName = "api-handler-role",
        isPublishVersion = true,
        runtime = DeploymentRuntime.JAVA17,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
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
public class ReportSenderLambda implements RequestHandler<S3Event, Void> {

    private final S3Service s3Service;
    private final SesService sesService;

    public ReportSenderLambda() {
        LambdaComponent component = DaggerLambdaComponent.create();
        this.s3Service = component.getS3Service();
        this.sesService = component.getSesService();
    }

    @Override
    public Void handleRequest(S3Event event, Context context) {
        for (S3EventNotification.S3EventNotificationRecord record : event.getRecords()) {
            String key = record.getS3().getObject().getUrlDecodedKey();
            if (!key.startsWith("reports/") ||
                    (!key.endsWith(".xlsx") && !key.endsWith(".pdf") && !key.endsWith(".csv"))) {
                context.getLogger().log("Skipping non-report file: " + key);
                continue;
            }
            context.getLogger().log("New report uploaded: " + key);

            Map<String, byte[]> reports = new HashMap<>();

            byte[] reportBytes = s3Service.downloadFromS3(key);

            reports.put(key, reportBytes);

            String managerEmail = System.getenv("MANAGER_EMAIL");
            sesService.sendReportEmail(managerEmail, reports);

            context.getLogger().log("Report sent to: " + managerEmail);
        }
        return null;
    }
}