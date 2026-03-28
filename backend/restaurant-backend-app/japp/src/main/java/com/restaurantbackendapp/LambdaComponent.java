package com.restaurantbackendapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.*;
import com.restaurantbackendapp.repository.*;
import com.restaurantbackendapp.router.Router;
import com.restaurantbackendapp.service.ReportService;
import com.restaurantbackendapp.service.S3Service;
import com.restaurantbackendapp.service.SesService;
import dagger.Component;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.sqs.SqsClient;

@Component(modules = {
        SerializationModule.class,
        RouteHandlersModule.class,
        AwsClientsModule.class,
        ConfigModule.class,
        RepositoriesModule.class,
        ServicesModule.class
})
public interface LambdaComponent {
    Router router();

    ObjectMapper objectMapper();

    ReservationRepository reservationRepository();

    SqsClient sqsClient();

    FeedbackRepository feedbackRepository();

    OrderRepository orderRepository();

    UserRepository userRepository();

    ReportRepository reportRepository();

    ReportService getReportService();

    SesService getSesService();

    SesClient sesClient();

    S3Service getS3Service();
}
