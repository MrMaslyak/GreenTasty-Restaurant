package com.restaurantbackendapp.handler.Integration.util;

import io.github.cdimascio.dotenv.Dotenv;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
import software.amazon.awssdk.services.sts.model.Credentials;

import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;

public class AwsTestCredentialsProvider {
    private AwsTestCredentialsProvider() {
    }

    public static AwsCredentialsProvider create(Dotenv dotenv) {
        String accessKey = getFromDotenvOrEnv(dotenv, "AWS_ACCESS_KEY_ID");
        String secretKey = getFromDotenvOrEnv(dotenv, "AWS_SECRET_ACCESS_KEY");
        String sessionToken = getFromDotenvOrEnv(dotenv, "AWS_SESSION_TOKEN");

        AwsSessionCredentials basicCredentials = AwsSessionCredentials.create(
                accessKey, secretKey, sessionToken
        );

        Region region = getRegionFromEnvOrDefault(dotenv);
        AssumeRoleResponse assumeRoleResponse;
        try (StsClient sts = StsClient.builder()
                .region(region)
                .credentialsProvider(StaticCredentialsProvider.create(basicCredentials))
                .build()) {

            assumeRoleResponse = sts.assumeRole(
                    AssumeRoleRequest.builder()
                            //FIXME: get role arn from environment
                            .roleArn("arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5")
                            .roleSessionName("integration-test-session")
                            .build()
            );
        }

        Credentials roleCredentials = assumeRoleResponse.credentials();

        return StaticCredentialsProvider.create(
                AwsSessionCredentials.create(
                        roleCredentials.accessKeyId(),
                        roleCredentials.secretAccessKey(),
                        roleCredentials.sessionToken()
                )
        );
    }

    private static Region getRegionFromEnvOrDefault(Dotenv dotenv) {
        //Should be defined in ApiHandler @EnvironmentVariables annotation
        String regionString = getFromDotenvOrEnv(dotenv, "REGION");
        // Return default region if env var is not set
        return regionString.isEmpty() ? Region.EU_NORTH_1 : Region.of(regionString);
    }
}
