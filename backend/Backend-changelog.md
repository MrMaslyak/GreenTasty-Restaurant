# Backend Changelog

## [2.0.0] - 2026-04-03 — Sprint 2

### New Features
- Reservation by Waiter endpoint
- Menu browsing endpoints (full menu, dish by id, static PDF)
- Feedback endpoints (leave, update, get by reservation)
- Reporting pipeline (Reports Handler, Reports Sender)
- Report API endpoints (GET/POST /report)
- Customer search endpoint
- Waiter details endpoint
- Service Provided reservation status
- SQS integration
- EventBridge Scheduler integration
- SES email integration
- PDF menu generation (S3 upload)
- Excel report generation

### Improvements
- Full backend refactoring (layered architecture)
- Extracted all repositories (R1-R4)
- Extracted all services (R5-R6, R9)
- Fixed N+1 problem in GetReservationHandler
- Dagger2 DI wiring for all components

### Bug Fixes
- S3 image URLs no longer contain access tokens
- Edit reservation button routing fixed
- Login status code changed from 422 to 401


## [1.0.0] - 2026-03-13 — Sprint 1

### New Features
- User registration / sign-in / sign-out / token refresh
- Role-based access (Customer / Waiter / Admin) via Cognito
- Get all locations
- Get location options (dropdown)
- Get available tables with timeslots
- Reservation create by Customer
- Reservation cancel
- Reservation update
- Get reservations list
- Get popular dishes
- Get speciality dishes by location
- Get location feedbacks (paginated, sorted)
- Infrastructure deployed via AWS Syndicate

#### Authentication
- `POST /auth/sign-up` — user registration with automatic role assignment via Cognito
- `POST /auth/sign-in` — user login, returns idToken, accessToken, refreshToken
- `POST /auth/sign-out` — invalidates the current session token
- `POST /auth/refresh` — issues a new access token using a refresh token

#### Locations
- `GET /locations` — returns full list of all restaurant locations with details
- `GET /locations/select-options` — returns lightweight list of locations for dropdown UI
- `GET /locations/{id}/speciality-dishes` — returns speciality dishes for a specific location
- `GET /locations/{id}/feedbacks` — returns paginated and sortable feedback list for a location

#### Dishes
- `GET /dishes/popular` — returns top 4 most ordered dishes across all locations

#### Tables & Reservations
- `GET /bookings/tables` — returns available tables with open timeslots, supports filtering by location, date, guests
- `POST /bookings/client` — creates a new reservation by Customer
- `GET /reservations` — returns all reservations for the authenticated customer
- `PATCH /reservations/{id}` — updates an existing reservation (time, guests)
- `DELETE /reservations/{id}` — cancels a reservation

### Infrastructure
- All resources deployed via AWS Syndicate
- API Gateway with Cognito authorizer (3 roles: CUSTOMER, WAITER, ADMIN)
- DynamoDB tables: Users, Locations, Tables, Reservations, Orders, MenuItems, Feedback, StaffEmailList
- S3 bucket for image storage and Swagger UI hosting
- CloudWatch logging enabled for all Lambda invocations