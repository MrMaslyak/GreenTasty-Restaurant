package com.restaurantbackendapp.di;

import com.restaurantbackendapp.handler.auth.RefreshTokenHandler;
import com.restaurantbackendapp.handler.auth.SignInHandler;
import com.restaurantbackendapp.handler.auth.SignOutHandler;
import com.restaurantbackendapp.handler.auth.SignUpHandler;
import com.restaurantbackendapp.handler.dishes.GetPopularDishesHandler;
import com.restaurantbackendapp.handler.dishes.GetSpecialityDishesHandler;
import com.restaurantbackendapp.handler.feedback.UpdateFeedbackHandler;
import com.restaurantbackendapp.handler.feedback.GetFeedbacksByReservationHandler;
import com.restaurantbackendapp.handler.feedbacks.CreateFeedbackHandler;
import com.restaurantbackendapp.handler.locations.GetLocationFeedbacksHandler;
import com.restaurantbackendapp.handler.locations.GetLocationOptionsHandler;
import com.restaurantbackendapp.handler.locations.GetLocationsHandler;
import com.restaurantbackendapp.handler.menu.GetDishByIdHandler;
import com.restaurantbackendapp.handler.menu.GetMenuHandler;
import com.restaurantbackendapp.handler.menu.GetStaticMenuHandler;
import com.restaurantbackendapp.handler.report.GenerateReportHandler;
import com.restaurantbackendapp.handler.report.GetReportHandler;
import com.restaurantbackendapp.handler.reservations.*;
import com.restaurantbackendapp.handler.tables.GetAvailableTablesHandler;
import com.restaurantbackendapp.handler.users.CustomerHandler;
import com.restaurantbackendapp.handler.users.WaiterHandler;
import com.restaurantbackendapp.router.RouteHandler;
import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;

/**
 * Dagger module that creates a {@code Set<RouteHandler>} of all RouteHandler implementations.
 * Register newly created RouteHandlers here to use them in Router.
 */
@Module
public interface RouteHandlersModule {
    @Binds
    @IntoSet
    RouteHandler bindSignInHandler(SignInHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindSignUpHandler(SignUpHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindSignOutHandler(SignOutHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindRefreshTokenHandler(RefreshTokenHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetLocationOptionsHandler(GetLocationOptionsHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetLocationsHandler(GetLocationsHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetPopularDishesHandler(GetPopularDishesHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetSpecialityDishesHandler(GetSpecialityDishesHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetAvailableTablesHandler(GetAvailableTablesHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetLocationFeedbacksHandler(GetLocationFeedbacksHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindCancelReservationsHandler(CancelReservationHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetReservationHandler(GetReservationHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindUpdateReservationHandler(UpdateReservationHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindCreateClientReservationHandler(CreateClientReservationHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindCreateWaiterReservationHandler(CreateWaiterReservationHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetMenuHandler(GetMenuHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetDishByIdHandler(GetDishByIdHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindUpdateFeedbackHandler(UpdateFeedbackHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindCreateFeedbackHandler(CreateFeedbackHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetStaticMenuHandler(GetStaticMenuHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetFeedbacksByReservationHandler(GetFeedbacksByReservationHandler handler);

    @Binds
    @IntoSet
    RouteHandler bingCustomerHandler(CustomerHandler handler);

    @Binds
    @IntoSet
    RouteHandler bingGenerateReportHandler(GenerateReportHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindGetReportHandler(GetReportHandler handler);

    @Binds
    @IntoSet
    RouteHandler bindWaiterHandler(WaiterHandler handler);
}
