package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.restaurantbackendapp.service.ReportService;
import com.restaurantbackendapp.service.S3Service;
import com.restaurantbackendapp.service.SesService;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.RuleEventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;

import java.util.HashMap;
import java.util.Map;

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
        @EnvironmentVariable(key = "MANAGER_EMAIL", value = "${manager_email}"),
        @EnvironmentVariable(key = "SES_SENDER_EMAIL", value = "${ses_sender_email}"),
        @EnvironmentVariable(key = "S3_BUCKET_IMAGE_NAME", value = "${tm5-images-bucket}")
})
public class ReportsSender implements RequestHandler<Object, Void> {

    private final ReportService reportService;
    private final SesService sesService;
    private final S3Service s3Service;

    public ReportsSender() {
        LambdaComponent component = DaggerLambdaComponent.create();

        this.reportService = component.getReportService();
        this.sesService = component.getSesService();
        this.s3Service = component.getS3Service();
    }

    ReportsSender(ReportService reportService, SesService sesService, S3Service s3Service) {
        this.reportService = reportService;
        this.sesService = sesService;
        this.s3Service = s3Service;
    }

    @Override
    public Void handleRequest(Object event, Context context) {
        context.getLogger().log("ReportsSender triggered by EventBridge");

        try {
            Map<String, String> reportUrls = reportService.generateWeeklyReport();
            context.getLogger().log("Reports generated in S3: " + reportUrls.keySet());

            Map<String, byte[]> fileAttachments = new HashMap<>();

            if (reportUrls.containsKey("excelUrl")) {
                fileAttachments.put("weekly_report.xlsx", s3Service.downloadFromS3("reports/weekly_report.xlsx"));
            }
            if (reportUrls.containsKey("pdfUrl")) {
                fileAttachments.put("weekly_report.pdf", s3Service.downloadFromS3("reports/weekly_report.pdf"));
            }
            if (reportUrls.containsKey("csvUrl")) {
                fileAttachments.put("weekly_report.csv", s3Service.downloadFromS3("reports/weekly_report.csv"));
            }

            String managerEmail = System.getenv("MANAGER_EMAIL");

            sesService.sendReportEmail(managerEmail, fileAttachments);

            context.getLogger().log("Report email with attachments sent successfully to: " + managerEmail);

        } catch (Exception e) {
            context.getLogger().log("Error during report generation or email sending: " + e.getMessage());
            throw new RuntimeException(e);
        }
        return null;
    }
}