# Backend Changelog

All notable changes to this project will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.0] - 2026-04-03 — Sprint 2

### Added
- Reservation by Waiter endpoint.
- Menu browsing endpoints (full menu, dish by id, static PDF).
- Feedback endpoints (leave, update, get by reservation).
- Reporting pipeline (Reports Handler, Reports Sender).
- Report API endpoints (GET/POST /report).
- Customer search endpoint.
- Waiter details endpoint.
- Service Provided reservation status.
- SQS integration.
- EventBridge Scheduler integration.
- SES email integration.
- PDF menu generation (S3 upload).
- Excel/pdf/csv report generation.

#### Bookings
- `POST /bookings/waiter` — allows an authenticated WAITER to create a reservation for either a registered customer or anonymous booking
- `GET /customers/options` — returns a list of customer options (email, firstName, lastName) for staff-assisted bookings

#### Feedback
- `POST /feedbacks` — create new feedback
- `PATCH /feedbacks/{id}` — updates an existing feedback record's rating and comment
- `GET /feedbacks/reservations/{id}` — retrieves a list of all feedback entries associated with a specific reservation

#### Waiter
- `GET /details/waiter/{id}` — retrieves details of a specific waiter, including their rating, by their ID

#### Dishes
- `GET /main/menu` — getting the menu
- `GET /main/menu/{id}` — get detailed information of a dish by its id
- `POST /main/menu/static` — generates the menu and export it as a PDF file in a table format

#### Reports
- `POST /report` — manually triggers the generation of a report in the specified format (EXCEL, PDF, or CSV) based on date ranges and location
- `GET /report` — retrieves aggregated data for 'Staff Performance' or 'Location Comparison' tables based on the selected date range and location

### Changed
- Full backend refactoring (layered architecture).
- Extracted all repositories (R1-R4).
- Extracted all services (R5-R6, R9).
- Fixed N+1 problem in GetReservationHandler.
- Dagger2 DI wiring for all components.

### Fixed
- S3 image URLs no longer contain access tokens.
- Edit reservation button routing fixed.
- Login status code changed from 422 to 401.


## [1.0.0] - 2026-03-13 — Sprint 1

### Added
- User registration / sign-in / sign-out / token refresh.
- Role-based access (Customer / Waiter / Admin) via Cognito.
- Get all locations.
- Get location options (dropdown).
- Get available tables with timeslots.
- Reservation create by Customer.
- Reservation cancel.
- Reservation update.
- Get reservations list.
- Get popular dishes.
- Get speciality dishes by location.
- Get location feedbacks (paginated, sorted).
- Infrastructure deployed via AWS Syndicate.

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