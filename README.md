# RentalSpace — Rental Property Management System

JavaFX desktop rental-property management application using SQLite, Maven, JDK 26, and JavaFX 26.

## Requirements
- JDK 26
- Maven 3.9+
- Internet connection on first Maven build
- Internet connection while using the map (OpenStreetMap tiles and Leaflet are loaded in the JavaFX WebView)

## Run
Open this folder as an existing Maven project in IntelliJ IDEA or Eclipse, then run:

```bash
mvn clean javafx:run
```

## Single property owner account
The first database initialization creates the sole property owner account:
- Username: `owner`
- Password: `owner123`

Change the demo password after the first sign-in. Account registration and additional login accounts are disabled. Tenant information remains available as property-management records; tenants do not have login accounts.

## Permissions
- **PROPERTY OWNER:** the only login role. It has full administrative access to every property and all management features, including tenants, leases, billing, payments, utilities, maintenance, and activity logs.
- There are no administrator accounts, tenant accounts, or user-account administration screens.

## Property and room management
- The Properties page lists all properties. Double-click a property to open its detail page.
- Rooms are managed inside the selected property's detail page; there is no separate Rooms navigation page.
- Add or edit a property location using the map picker. Click the map to set the pin; latitude and longitude are copied into the property form and saved with the property. Coordinates can also be entered manually and are range-validated.
- The Overview dashboard displays a map with pins for saved property coordinates.

## Database and migration
The local SQLite file `rental_management.db` is created in the application's working directory. Back it up before replacing the project or deleting the database. On startup, existing databases are migrated to a single active PROPERTY OWNER account. The existing primary account is retained (including its password), other login accounts are removed, tenant records are retained without login links, and all properties are assigned to the owner. If no account exists, the default owner credentials above are created.

## Notes
The map uses Leaflet and OpenStreetMap tiles, so the map view needs an internet connection. If map tiles are unavailable, latitude and longitude can also be entered manually. This is a local desktop application; for deployment to multiple computers or users, authentication and database access should be moved behind a secured server API with server-side authorization.


## Latest UI and workflow updates
- Removed Leases, Billing & Invoices, Payments, Utilities, and Maintenance from the left navigation.
- Billing & Invoices, Payments, Utilities, and Maintenance are available from the selected room's service buttons.
- Vacant rooms can have a tenant profile created and assigned directly from the room screen.
- The map picker now reads the selected marker coordinates from the map when Save is confirmed, then persists them with the property.
- Room detail loading uses explicit room/property columns to avoid duplicate SQL result-column names.

Recent UI fixes:
- Fixed the room details screen crash caused by casting the room-services GridPane to a Label.
- Changed muted/gray UI text to white for better contrast.
- New properties now ask for a room count and create that number of vacant rooms automatically.
