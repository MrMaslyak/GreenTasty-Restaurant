package com.restaurantbackendapp.di;

import com.restaurantbackendapp.handler.users.CustomerHandler;
import com.restaurantbackendapp.repository.*;
import com.restaurantbackendapp.service.*;

import dagger.Module;
import dagger.Provides;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.ses.SesClient;

@Module
public class ServicesModule {
    @Provides
    ReservationService provideReservationService(ReservationRepository reservationRepository,
                                                 TableRepository tableRepository,
                                                 LocationRepository locationRepository,
                                                 FeedbackRepository feedbackRepository,
                                                 UserRepository userRepository,
                                                 StaffRepository staffRepository) {
        return new ReservationService(reservationRepository, tableRepository, feedbackRepository, locationRepository, userRepository, staffRepository);
    }

    @Provides
    LocationService provideLocationService(LocationRepository locationRepository) {
        return new LocationService(locationRepository);
    }

    @Provides
    TableService provideTableService(ReservationRepository reservationRepository,
                                     TableRepository tableRepository,
                                     LocationRepository locationRepository) {
        return new TableService(tableRepository, locationRepository, reservationRepository);
    }

    @Provides
    FeedbackService provideFeedbackService(FeedbackRepository feedbackRepository,
                                           ReservationRepository reservationRepository,
                                           LocationRepository locationRepository,
                                           UserRepository userRepository) {
        return new FeedbackService(feedbackRepository, reservationRepository, locationRepository, userRepository);
    }

    @Provides
    DishService provideDishService(DishRepository dishRepository, LocationRepository locationRepository) {
        return new DishService(dishRepository, locationRepository);
    }

    @Provides
    MenuService provideDMenuService(DishRepository dishRepository, S3Service s3Service) {
        return new MenuService(dishRepository, s3Service);
    }

    @Provides
    UserService provideUserService(UserRepository userRepository) {
        return new UserService(userRepository);
    }

    @Provides
    S3Service provideS3Service(S3Client s3Client) {
        return new S3Service(s3Client);
    }



    @Provides
    ReservationSchedulerService provideReservationSchedulerService(SchedulerClient schedulerClient) {
        return new ReservationSchedulerService(schedulerClient);
    }

    @Provides
    ReportService provideReportService(S3Service s3Service, ReportRepository reportRepository, LocationRepository locationRepository) {
        return new ReportService(s3Service, reportRepository, locationRepository);
    }

    @Provides
    SesService provideSesService(SesClient sesClient) {
        return new SesService(sesClient);
    }
}
