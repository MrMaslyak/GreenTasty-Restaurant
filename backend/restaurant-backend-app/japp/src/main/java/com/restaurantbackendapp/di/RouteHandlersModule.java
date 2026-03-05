package com.restaurantbackendapp.di;

import com.restaurantbackendapp.handler.*;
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
}
