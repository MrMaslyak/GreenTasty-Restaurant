package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.CustomerSearchResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;

public class UserMapper {

    private UserMapper() {
    }

    public static User fromAttributeValue(Map<String, AttributeValue> item) {
        String userId = DynamoDbAttributeHelper.getStringOrEmpty(item, "userId");
        String email = DynamoDbAttributeHelper.getStringOrEmpty(item, "email");
        String firstName = DynamoDbAttributeHelper.getStringOrEmpty(item, "firstName");
        String lastName = DynamoDbAttributeHelper.getStringOrEmpty(item, "lastName");
        String roleStr = DynamoDbAttributeHelper.getStringOrEmpty(item, "role");
        UserRole role = UserRole.valueOf(roleStr);
        String avatarUrl = DynamoDbAttributeHelper.getStringOrEmpty(item, "avatarUrl");
        String createdAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdAt");
        String updatedAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "updatedAt");

        return new User(userId, email, firstName, lastName, role, photoUrl, createdAt, updatedAt);
    }

    public static CustomerSearchResponse toCustomerSearchResponse(User user) {
        if (user == null) {
            return null;
        }

        String firstName = user.firstName != null ? user.firstName : "";
        String lastName = user.lastName != null ? user.lastName : "";

        return new CustomerSearchResponse(
                user.email,
                firstName,
                lastName
        );
        return new User(userId, email, role, firstName, lastName, avatarUrl, createdAt, updatedAt);
    }
}
