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
    FeedbackService provideFeedbackService(FeedbackRepository feedbackRepository, UserRepository userRepository,
                                           ReservationRepository reservationRepository) {
        return new FeedbackService(feedbackRepository, userRepository, reservationRepository);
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
