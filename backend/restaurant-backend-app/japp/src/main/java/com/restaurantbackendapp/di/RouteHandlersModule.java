package com.restaurantbackendapp.di;

import com.restaurantbackendapp.handler.RefreshTokenHandler;
import com.restaurantbackendapp.handler.SignInHandler;
import com.restaurantbackendapp.handler.SignOutHandler;
import com.restaurantbackendapp.handler.SignUpHandler;
import com.restaurantbackendapp.router.RouteHandler;
import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;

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
}
