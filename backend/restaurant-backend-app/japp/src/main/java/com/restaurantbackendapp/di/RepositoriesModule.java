package com.restaurantbackendapp.di;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.repository.*;
import dagger.Module;
import dagger.Provides;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Module
public class RepositoriesModule {
    @Provides
    ReservationRepository provideReservationRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new ReservationRepository(tablePrefix, dynamoDb);
    }

    @Provides
    LocationRepository provideLocationRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new LocationRepository(dynamoDb, tablePrefix);
    }

    @Provides
    TableRepository provideTableRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new TableRepository(dynamoDb, tablePrefix);
    }

    @Provides
    FeedbackRepository provideFeedbackRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new FeedbackRepository(dynamoDb, tablePrefix);
    }

    @Provides
    DishRepository provideDishRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new DishRepository(dynamoDb, tablePrefix);
    }

    @Provides
    StaffRepository provideStaffRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new StaffRepository(dynamoDb, tablePrefix);
    }

    @Provides
    UserRepository provideUserRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new UserRepository(dynamoDb, tablePrefix);
    }

    @Provides
    OrderRepository provideOrderRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new OrderRepository(dynamoDb, tablePrefix);
    }

    @Provides
    ReportRepository provideReportRepository(@TablePrefix String tablePrefix, DynamoDbClient dynamoDb) {
        return new ReportRepository(dynamoDb, tablePrefix);
    }
}
