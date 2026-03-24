package com.restaurantbackendapp.util;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.model.JwtPayload;
import com.restaurantbackendapp.model.enums.UserRole;

import java.util.Base64;
import java.util.List;
import java.util.Map;

public class JWTUtil {
    private JWTUtil() {
    }

    public static String extractToken(APIGatewayProxyRequestEvent request) {
        Map<String, String> headers = request.getHeaders();
        String authHeader = headers == null ? null
                : headers.entrySet().stream()
                .filter(e -> "authorization".equalsIgnoreCase(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);

        if (authHeader == null) {
            throw new InvalidTokenException("Authorization header is required");
        }

        return authHeader.startsWith("Bearer ") ? authHeader.substring(7) : authHeader;
    }

    public static String extractEmail(String token, ObjectMapper objectMapper) {
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new InvalidTokenException("Invalid JWT format");
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
            Map<String, Object> claims = objectMapper.readValue(payload, Map.class);
            Object email = claims.get("email");
            if (email == null) throw new InvalidTokenException("No email claim in token");
            return email.toString();
        } catch (InvalidTokenException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidTokenException("Failed to parse JWT payload", e);
        }
    }

    public static String extractRole(String token, ObjectMapper objectMapper) {
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new InvalidTokenException("Invalid JWT format");
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
            Map<String, Object> claims = objectMapper.readValue(payload, Map.class);

            Object groups = claims.get("cognito:groups");
            if (groups == null) throw new InvalidTokenException("No groups claim in token");


            java.util.List<?> groupList = (java.util.List<?>) groups;
            if (groupList.isEmpty()) throw new InvalidTokenException("Groups list is empty");

            return groupList.get(0).toString();
        } catch (InvalidTokenException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidTokenException("Failed to parse JWT payload", e);
        }
    }

    public static JwtPayload decodeJwt(String token, ObjectMapper objectMapper) throws InvalidTokenException {
        String[] parts = token.split("\\.");
        if (parts.length < 2) {
            throw new InvalidTokenException("Invalid JWT format");
        }
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
            Map<String, String> claims = objectMapper.readValue(payload, new TypeReference<>() {
            });

            String email = claims.get("email");
            if (email == null) {
                throw new InvalidTokenException("No email claim in token");
            }

            String groups = claims.get("cognito:groups");
            if (groups == null) {
                throw new InvalidTokenException("No groups claim in token");
            }

            List<String> groupList = objectMapper.readValue(groups, new TypeReference<>() {
            });
            if (groupList.isEmpty()) {
                throw new InvalidTokenException("Groups list is empty");
            }

            UserRole role;
            try {
                role = UserRole.valueOf(groupList.get(0));
            } catch (IllegalArgumentException e) {
                throw new InvalidTokenException("Failed to parse group " + groupList.get(0));
            }

            return new JwtPayload(email, role);
        } catch (InvalidTokenException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidTokenException("Failed to parse JWT payload", e);
        }
    }
}
