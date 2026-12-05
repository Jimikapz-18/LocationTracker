# LocationTracker: notes for Claude Code

Real-time location sharing app: Angular 20 client (`tracker/`) + Java 17 / Spring Boot 3.5 API (`backend/`).
Friends see each other's live location on a Leaflet map.

## History
- The backend was originally ASP.NET Core 8 + EF Core + SignalR (see commit `31d34fd` and earlier).
- Branch `spring-boot-backend` ports it to Spring Boot, keeping the same REST routes and JSON shapes,
  so only the Angular real-time service changed (`tracker/src/services/location-hub.service.ts`,
  SignalR -> `@stomp/stompjs`).

## Backend layout (`backend/src/main/java/com/locationtracker`)
- `controller/` REST: `AuthController` (`/api/auth/register|login`), `FriendController` (`/api/friend/...`)
- `service/` `AuthService`, `FriendService` (send/accept/reject/cancel workflow), `LocationService`
- `model/` JPA entities `User`, `FriendRequest`, `UserLocation`; table/column names match the old EF Core schema
  (PhysicalNamingStrategyStandardImpl), `FriendRequestStatus` stored as ordinal (Pending=0, Accepted=1)
- `repository/` Spring Data JPA, incl. JPQL for friend lookup
- `security/` stateless JWT (jjwt 0.12): `JwtService`, `JwtAuthenticationFilter`, `AuthenticatedUser` (Principal name = user id)
- `websocket/` STOMP: CONNECT frame must carry `Authorization: Bearer <jwt>` (`StompAuthChannelInterceptor`);
  clients publish to `/app/location`; updates go only to accepted friends on `/user/queue/locations`
- `exception/GlobalExceptionHandler` returns `{"message": "..."}` (the Angular client reads `error.message`)

## Commands
```bash
cd backend && mvn test             # 11 tests on in-memory H2 (no SQL Server needed)
cd backend && mvn spring-boot:run  # needs JWT_KEY (32+ chars) and SQL Server env vars, see README
cd tracker && npm install && npm start
```

## Verification status
Verified on 2026-12-05 (JDK 21, Maven 3.9, Node 24). No source changes were needed — it compiled and
went green on the first run.

- Backend: `mvn test` → **BUILD SUCCESS, 11/11 tests pass**, no compiler warnings.
  (`ApiIntegrationTest` MockMvc auth + friend workflow, `LocationServiceTest`,
  `LocationWebSocketTest` real port + STOMP + friends-only delivery + token rejection.)
- Angular client: `tsc --noEmit -p tsconfig.app.json` and `ng build --configuration development` both pass.
- End to end in a browser, API on H2 + `ng serve`: register, login, map loads, console logs
  `WebSocket (STOMP) connected`, own marker appears, user search, friendship status and
  send-friend-request all work; recipient sees the request on `/api/friend/incomingrequests`.
  No console errors on any route.
- **Not yet verified:** a run against a real SQL Server instance. The entity mapping targets the old
  EF Core table/column names, but no live SQL Server database has been opened with it.

### Running the API without SQL Server
H2 is a test-scoped dependency, so `spring-boot:run` cannot use it. To start the app on H2:

```bash
cd backend
mvn test-compile
mvn dependency:build-classpath -Dmdep.outputFile=cp.txt -Dmdep.includeScope=test
java -cp "target/classes:target/test-classes:$(cat cp.txt)" \
     com.locationtracker.LocationTrackerApplication --spring.profiles.active=test
```

(On Windows use `;` as the classpath separator.) The `test` profile supplies the in-memory H2 URL and a
throwaway `jwt.key`, so no environment variables are needed.

## Next steps
1. Run against a real SQL Server instance and confirm the existing tables/rows still load.
2. Merge `spring-boot-backend` into `master` once that passes.
3. The in-progress .NET online-presence work (`PresenceTracker`, `FriendPresenceResponse`, the
   `LocationHub` and Angular changes around it) is **not** part of this port. It needs reimplementing
   on top of STOMP if it is still wanted.
