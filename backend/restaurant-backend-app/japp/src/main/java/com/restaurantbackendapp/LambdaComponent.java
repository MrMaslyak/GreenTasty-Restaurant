package com.restaurantbackendapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.*;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.OrderRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.router.Router;
import dagger.Component;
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
}
