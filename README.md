# LocationTracker

LocationTracker is a real-time location sharing application. The Angular client provides account registration and login, friend requests, and a map for viewing friends' live locations. The Spring Boot API handles authentication and friend management, and pushes live location updates to each user's friends over WebSocket (STOMP).

The API was originally ASP.NET Core 8 (EF Core + SignalR) and has been ported to Spring Boot. The REST routes, JSON shapes, database schema and BCrypt password hashes are unchanged, so the Angular client is the same apart from its real-time service, which now speaks STOMP instead of SignalR.

## Technology

- Angular 20, TypeScript, Bootstrap, and Leaflet
- Java 17+, Spring Boot 3.5 (Spring Web, Spring Security, Spring Data JPA / Hibernate)
- SQL Server
- WebSocket with STOMP (`@stomp/stompjs` on the client)
- JWT bearer authentication, BCrypt password hashing
- JUnit 5 + MockMvc integration tests (H2 in-memory database)

## Prerequisites

- JDK 17 or newer and Maven 3.9+ (or IntelliJ IDEA, which bundles Maven)
- Node.js and npm
- SQL Server

## Configuration

The API reads its settings from environment variables, so no secrets are stored in the repository:

| Variable       | Purpose                                   | Default |
|----------------|-------------------------------------------|---------|
| `JWT_KEY`      | JWT signing key, **at least 32 characters** | none (required) |
| `DB_URL`       | JDBC URL of the SQL Server database       | `jdbc:sqlserver://localhost:1433;databaseName=LocationTracker;encrypt=true;trustServerCertificate=true` |
| `DB_USERNAME`  | Database user                             | `sa` |
| `DB_PASSWORD`  | Database password                         | empty |
| `CORS_ORIGINS` | Allowed browser origins (comma-separated) | `http://localhost:4200` |
| `PORT`         | API port                                  | `8080` |

Tables are created or updated automatically on startup (`spring.jpa.hibernate.ddl-auto=update`). Table and column names, the friend-request status values and the BCrypt password hashes match the earlier .NET version, so an existing database should keep working (this has not been tested against a live SQL Server).

The Angular development API URL is in `tracker/environment/environment.ts` and defaults to `http://localhost:8080`.

## Run locally

Start the API (Linux/macOS shown; on Windows PowerShell use `$env:JWT_KEY="..."`):

```bash
cd backend
export JWT_KEY="<a long random signing key, 32+ characters>"
export DB_PASSWORD="<your SQL Server password>"
mvn spring-boot:run
```

In IntelliJ IDEA, open the `backend` folder as a Maven project, set the same environment variables in the run configuration, and run `LocationTrackerApplication`.

In a second terminal, install the client dependencies and start Angular:

```bash
cd tracker
npm install
npm start
```

Open `http://localhost:4200`. Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

## API

| Method | Path                           | Description |
|--------|--------------------------------|-------------|
| POST   | `/api/auth/register`           | Create an account |
| POST   | `/api/auth/login`              | Get a JWT |
| GET    | `/api/friend/search?username=` | Find users by user name |
| GET    | `/api/friend/status?userId=`   | Friendship status with a user |
| GET    | `/api/friend/incomingrequests` | Pending requests sent to me |
| POST   | `/api/friend/request/send`     | Send a request |
| POST   | `/api/friend/request/accept`   | Accept a request |
| POST   | `/api/friend/request/reject`   | Reject a request |
| POST   | `/api/friend/request/cancel`   | Cancel a request I sent |

Real-time channel: connect to `ws://localhost:8080/ws` with an `Authorization: Bearer <jwt>` header in the STOMP CONNECT frame, publish `{ "latitude", "longitude" }` to `/app/location`, and subscribe to `/user/queue/locations` to receive friends' positions.

## Test and build

```bash
cd backend
mvn test            # 11 integration tests on an in-memory H2 database, no SQL Server needed
mvn package         # builds target/location-tracker-api-1.0.0.jar

cd ../tracker
npm ci
npm run build
```

The backend tests cover the auth and friend-request workflow through MockMvc, and the STOMP channel
against a real server port — including that a location update reaches an accepted friend, that a
non-friend receives nothing, and that a CONNECT frame with a missing or forged token is rejected.

### Trying the API without SQL Server

H2 is a test-scoped dependency, so `mvn spring-boot:run` cannot use it. To start the app on an
in-memory database instead:

```bash
cd backend
mvn test-compile
mvn dependency:build-classpath -Dmdep.outputFile=cp.txt -Dmdep.includeScope=test
java -cp "target/classes:target/test-classes:$(cat cp.txt)" \
     com.locationtracker.LocationTrackerApplication --spring.profiles.active=test
```

On Windows, use `;` instead of `:` as the classpath separator. The `test` profile supplies the H2 URL
and a throwaway signing key, so no environment variables are needed. Data is discarded on shutdown.

## Status

Verified on 2026-12-05 with JDK 21, Maven 3.9 and Node 24:

- `mvn test` — build succeeds, 11/11 tests pass
- `tsc --noEmit` and `ng build --configuration development` — both pass
- End to end in a browser against the API on H2 — register, login, the live map (STOMP connects and the
  marker updates), user search, friendship status and sending a friend request all work

Running against a real SQL Server instance has not been tested yet.

## Project layout

```text
backend/   Spring Boot API: controllers, services, JPA repositories, JWT security, STOMP WebSocket
tracker/   Angular client
```
