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

## Verification status (important)
- Angular client: `ng build --configuration development` and `tsc --noEmit` pass.
- Backend: written in an environment without Maven Central access, so it has **never been compiled or run**.
  All files pass a Java syntax parser and internal imports resolve. First job: run `mvn test`, fix any
  compile/test failures, then run the app against SQL Server and try the Angular client end to end.
- Tests: `ApiIntegrationTest` (MockMvc auth + friend workflow), `LocationServiceTest`,
  `LocationWebSocketTest` (real port, STOMP, friends-only delivery, token rejection).

## Next steps
1. `mvn test` until green.
2. Manual end-to-end run (two browsers, two accounts, become friends, see live markers).
3. Merge `spring-boot-backend` into `main` once both pass.
