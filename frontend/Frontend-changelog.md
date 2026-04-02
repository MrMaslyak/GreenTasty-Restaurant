# Frontend Changelog

All notable changes to this project will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.0] - 2026-04-03 — Sprint 2

### Added
- **Admin & Reports**:
  - Full UI integration for `/report` (GET and POST).
  - Functional filters for the Admin Dashboard to refine reporting data.
  - Calendar UI component for date range selection.
- **Feedback System**:
  - Tabbed interface in 'Give Feedback' modal to switch between "Service" and "Culinary Experience".
  - Interactive 5-star rating component and optional comments textarea.
  - Employee info section within feedback forms (avatar, name, role, average rating).
  - Integration of `/feedback` POST and PATCH endpoints with the backend.
- **Menu Page**:
  - Implementation of `/menu` endpoint and navigational routing.
  - Dual-purpose menu filters (category types and sorting tabs).
  - `MenuList` component and `DishDetailsModal` for comprehensive dish information.
- **Waiter Dashboard**:
  - `WaiterReservationsList` and `WaiterReservationCard` for a dedicated staff grid view.
  - `WaiterReservationModal` to separate staff workflows from customer-facing booking.
  - Animated `CustomerCheckbox` for toggling between "Visitor" and "Existing Customer" states.

### Changed
- **UI/UX Improvements**:
  - Integrated a reusable `Loader` component across all GET requests.
  - Added static menu links on the homepage with `target="_blank"` attributes.
  - Improved modal scrolling for long forms using `@headlessui/react`.
  - Implemented smooth animations for radio buttons and form expansions.
- **Code Maintainability**:
  - Performed file splitting on the Reservation page to improve project structure.
  - Refactored inputs into a reusable `InputTemplate`.

### Fixed
- **Status & Navigation**:
  - Added status labels to indicate reservation capacity changes.
  - Removed unnecessary admin staff links.
- **Authentication & Forms**:
  - Enabled disabling for the sign-out button during processing.
  - Fixed layout constraints for long modal forms preventing content cut-off.
  - Added "Download" label specifically for dropdown components on the Admin page.

---

## [1.0.0] - 2026-03-13 — Sprint 1

### Added
- **Authentication**:
  - User Sign-Up UI with full API integration.
  - User Sign-In and Sign-Out UI components.
  - Refresh Token API call logic for session persistence.
- **Book a Table Page**:
  - Search filter bar (Location, Date, Time, Guests) and results grid.
  - Integration of `react-datepicker` and `useAvailableTables` hook via React Query.
- **Reservations Functionality**:
  - Core system with `ReservationModal` and `ReservationSuccessModal`.
  - Integration for `POST /bookings/client` and `/reservations/:id` (GET, PATCH, DELETE).
- **Core Layout**:
  - Cross-page Header navigation and Main page UI layout.

### Changed
- **Build Tooling**:
  - Migrated frontend build system to **Vite**.

### Fixed
- Fixed reservation card time slot parsing issues related to local time.
- Resolved UI input synchronization and header navigation path errors.

### Infrastructure
- Configured **AWS S3** for Static Web Site Hosting.