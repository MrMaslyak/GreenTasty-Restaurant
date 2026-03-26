package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.restaurantbackendapp.service.ReportService;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.RuleEventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;

@LambdaHandler(
        lambdaName = "reports-sender",
        roleName = "api-handler-role",
        isPublishVersion = true,
        runtime = DeploymentRuntime.JAVA17,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@RuleEventSource(
        targetRule = "weekly-reports-rule"
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "REGION", value = "${region}"),
        @EnvironmentVariable(key = "TABLE_PREFIX", value = "dev"),
        @EnvironmentVariable(key = "S3_BUCKET_IMAGE_NAME", value = "${tm5-images-bucket}")
})
public class ReportsSender implements RequestHandler<Object, Void> {

    private final ReportService reportService;

    public ReportsSender() {
        LambdaComponent component = DaggerLambdaComponent.create();
        this.reportService = component.getReportService();
    }

    @Override
    public Void handleRequest(Object event, Context context) {
        context.getLogger().log("ReportsSender triggered by EventBridge");

        try {
            reportService.generateWeeklyReport();
            context.getLogger().log("Report generation finished successfully.");
        } catch (Exception e) {
            context.getLogger().log("Error during report generation: " + e.getMessage());
            throw new RuntimeException(e);
        }
        return null;
    }
}