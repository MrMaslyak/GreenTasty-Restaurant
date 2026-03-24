package com.restaurantbackendapp.di;

import com.restaurantbackendapp.handler.users.CustomerHandler;
import com.restaurantbackendapp.repository.*;
import com.restaurantbackendapp.service.*;
import dagger.Module;
import dagger.Provides;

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
    MenuService provideDMenuService(DishRepository dishRepository) {
        return new MenuService(dishRepository);
    }

    @Provides
    UserService provideUserService(UserRepository userRepository) {
        return new UserService(userRepository);
    }
}
