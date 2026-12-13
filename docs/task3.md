# Task: Implement Real-Time Vehicle Tracking

**For:** Gemini Hydrogen 4 — High Mode

## 1. First: Understand the Existing Codebase

Before making any changes, thoroughly inspect the existing project.

- Understand the backend architecture, entities, repositories, services, controllers, and existing APIs.
- Understand how vehicles, drivers, trips, routes, and journey statuses are currently represented.
- Inspect the frontend architecture and existing map or location-related components.
- Identify the existing Redis configuration and WebSocket infrastructure, if any.
- Follow the existing coding conventions and architectural patterns.

Do not immediately start implementing. First understand how the current system works and identify where tracking should integrate.

Avoid unnecessary refactoring or introducing duplicate implementations.

## 2. Backend: Location Update Processing

Implement a dedicated `TrackingService` to process real-time vehicle location updates.

The tracking system should support the following information:

- `vehicleId`
- `latitude`
- `longitude`
- `speed`
- `timestamp`
- `heading` (optional)
- `ignitionStatus` (optional)

### Processing requirements

1. Validate the incoming location data.
2. Verify that the vehicle exists.
3. Process tracking updates only for vehicles associated with an active journey or a vehicle currently in the `IN_TRANSIT` state.
4. Reject invalid or out-of-order location updates.
5. Handle duplicate and delayed updates safely.
6. Update the vehicle's latest tracking state.
7. Publish the updated state to the frontend through WebSockets.

Do not allow old GPS updates to overwrite newer location information.

## 3. Redis and Location Storage Architecture

Use Redis for maintaining the latest real-time tracking state of each vehicle.

Suggested Redis key:

`tracking:vehicle:{vehicleId}`

Store information such as:

- Latest latitude and longitude
- Speed
- Heading
- Last received GPS timestamp
- Last server-received timestamp
- Current tracking status
- Relevant journey information

### Important storage distinction

Redis should primarily maintain the **latest location state**. Do not assume that every GPS update must be permanently stored in Redis.

Design a separate historical storage strategy for GPS points if required for:

- Previous journey playback
- Route history
- Journey analytics
- Distance calculations
- Historical reporting

Evaluate the existing database architecture before deciding how historical GPS data should be persisted.

Avoid writing every GPS update to the primary database without considering write volume, indexing, retention, and performance.

Redis data should have an appropriate expiration and cleanup strategy. Ensure that the expiration mechanism does not accidentally remove active tracking information.

## 4. ETA Calculation — Road Distance Is Mandatory

ETA must be calculated using the actual road route, not straight-line geographical distance.

**Do not use the Haversine distance between the current GPS coordinates and destination as the final ETA distance.**

The implementation should:

1. Obtain the vehicle's latest valid location.
2. Identify the journey destination.
3. Calculate the road route from the current location to the destination.
4. Obtain the remaining road distance.
5. Estimate the remaining travel time using road distance and an appropriate travel-speed estimate.
6. Recalculate ETA when meaningful location updates or route changes occur.

Evaluate suitable routing providers:

- Google Maps Directions API
- Mapbox Directions API
- OpenStreetMap-based routing with OSRM
- GraphHopper

Prefer an existing mapping or routing provider if the project already uses one.

### Performance considerations

- Avoid making unnecessary routing API calls for every GPS update.
- Use caching and sensible recalculation intervals.
- Recalculate when the vehicle has moved sufficiently or the route has materially changed.
- Handle routing API failures gracefully.
- Provide a sensible fallback when road-distance information is temporarily unavailable.

The frontend should display the remaining road distance and estimated arrival time.

## 5. Vehicle Tracking Statuses

Implement the following tracking statuses. Keep journey progress statuses separate from GPS connectivity and movement statuses wherever appropriate.

### Journey progress statuses

- `DEPARTED` — Vehicle has started its journey.
- `IN_TRANSIT` — Vehicle is travelling towards its destination.
- `HALFWAY` — Vehicle has crossed approximately half of the journey's road distance.
- `APPROACHING_DESTINATION` — Vehicle is nearing its destination.
- `ARRIVED` — Vehicle has reached its destination.

### Tracking and movement statuses

#### `HALTED`

A vehicle should be marked `HALTED` only when **fresh location updates are continuously being received and those updates indicate that the vehicle is not moving**.

Requirements:

- Use consecutive location updates to determine whether the vehicle is stationary.
- Consider GPS speed and changes in geographical coordinates.
- Account for minor GPS drift and location inaccuracies.
- Use a configurable movement threshold and suitable confirmation logic to avoid false halt detection.
- Do not mark a vehicle as halted based on a single GPS update.
- Continue monitoring incoming updates while the vehicle is halted.
- When fresh updates indicate that the vehicle has started moving again, update its movement status accordingly.

The stationary detection logic should be configurable and should avoid repeatedly switching between moving and halted because of GPS noise.

#### `LOCATION_STALE`

A vehicle should be marked `LOCATION_STALE` when:

**No new location update has been received for 15 minutes.**

Requirements:

- Track the timestamp of the last successfully received location update.
- If the time elapsed since the last received update reaches 15 minutes, mark the tracking status as `LOCATION_STALE`.
- This status represents missing or outdated GPS information, not a stationary vehicle.
- Do not infer that the vehicle is halted simply because no updates are arriving.
- When a new valid location update is received, restore normal tracking and recalculate the movement status using the incoming data and subsequent updates.
- Ensure stale detection works even when no new GPS events arrive. Use an appropriate scheduled/background mechanism rather than relying exclusively on incoming location events.

**Important: `HALTED` and `LOCATION_STALE` must be mutually exclusive tracking states.**

The distinction is:

| Condition | Tracking status |
|---|---|
| Fresh updates show that the vehicle is moving | Moving / normal tracking |
| Fresh updates show that the vehicle is stationary | `HALTED` |
| No location update received for 15 minutes | `LOCATION_STALE` |

If a vehicle was previously `HALTED` and then stops sending updates for 15 minutes, its status must transition to `LOCATION_STALE`.

A vehicle must not remain marked `HALTED` when its location information has become stale.

## 6. Location and Geographical Context

The tracking interface should provide useful geographical context.

Where possible, identify:

- Current city
- District or region
- Nearby location or landmark
- Origin
- Destination

Evaluate reverse geocoding or geofencing for this functionality.

Do not call a reverse-geocoding API for every incoming GPS update. Use caching and sensible update intervals.

Prefer geofencing or cached geographical information where appropriate.

## 7. Real-Time Updates Using WebSockets

Implement real-time location broadcasting using the existing WebSocket infrastructure. If no suitable infrastructure exists, evaluate and implement Spring WebSocket/STOMP.

Suggested topic:

`/topic/tracking/{vehicleId}`

The backend should publish updates containing:

- Vehicle ID
- Latitude and longitude
- Speed
- Heading
- Last location update timestamp
- Tracking status (`HALTED`, `LOCATION_STALE`, or normal tracking)
- Journey progress status
- Remaining road distance
- ETA
- Relevant geographical context

### Security

- Ensure that only authorized users can subscribe to tracking information.
- Verify that a user has permission to access the requested vehicle or journey.
- Do not expose tracking information publicly.
- Follow the existing authentication and authorization architecture.

## 8. Frontend: Real-Time Tracking Map

The map should not open automatically.

Add a **View Map** button to the relevant vehicle or journey interface.

Only when the user explicitly clicks this button should the tracking map open.

The map should display:

1. Journey origin.
2. Journey destination.
3. Current vehicle location.
4. Actual road route/polyline.
5. Vehicle movement along the route.
6. Remaining road distance.
7. Estimated arrival time.
8. Current vehicle tracking status.
9. Relevant geographical context.

### Map behavior

- Update the vehicle marker in real time using WebSocket events.
- Animate marker movement smoothly where appropriate.
- Keep the road route visible.
- Clearly distinguish the current vehicle location from the destination.
- Display `HALTED` when fresh GPS updates indicate that the vehicle is stationary.
- Display `LOCATION_STALE` when no location update has been received for 15 minutes.
- Show the timestamp of the last received location update.
- Do not display an outdated location as if it were live.

If the location becomes stale, clearly communicate that the vehicle's current position cannot be confirmed.

### Mapping provider

Inspect the existing project before choosing a provider.

Evaluate:

- Google Maps
- Mapbox
- OpenStreetMap with OSRM or GraphHopper

Prefer consistency with the existing frontend and backend architecture.

## 9. Historical Tracking and Journey Playback

Evaluate whether historical GPS data should be retained for journey playback and analytics.

If implemented:

- Store historical GPS points separately from Redis's latest-state cache.
- Associate every point with its vehicle and journey.
- Preserve timestamps.
- Avoid duplicate and out-of-order historical records.
- Consider data retention and storage volume.
- Provide a foundation for replaying a completed journey on a map.

Do not implement unnecessary historical storage if the current product does not require it, but document the recommended architecture.

## 10. Reliability and Performance

The tracking system must be designed to handle multiple vehicles sending frequent GPS updates.

Consider:

- Concurrent location updates.
- Redis read/write performance.
- WebSocket connection management.
- Background stale-location detection.
- Routing API rate limits.
- Reverse-geocoding API rate limits.
- GPS inaccuracies and drift.
- Delayed, duplicated, and out-of-order updates.
- Network interruptions and reconnections.
- Redis or external API failures.

Do not block the location-update processing pipeline while waiting for slow external APIs.

Use asynchronous processing or caching where appropriate.

## 11. Testing Requirements

Add suitable tests for the tracking implementation.

At minimum, verify:

### Location processing

- Valid location updates are accepted.
- Invalid coordinates are rejected.
- Out-of-order updates are rejected.
- Updates for inactive journeys are handled correctly.
- Redis stores the latest valid location.

### Movement and stale detection

- Fresh updates showing movement do not produce `HALTED`.
- Consecutive fresh updates showing no movement eventually produce `HALTED`.
- Minor GPS drift does not incorrectly classify a stationary vehicle as moving.
- No update for less than 15 minutes does not produce `LOCATION_STALE`.
- No update for 15 minutes or more produces `LOCATION_STALE`.
- A previously halted vehicle becomes `LOCATION_STALE` after 15 minutes without updates.
- A new valid update restores normal tracking.
- A stale vehicle is never classified as halted solely because updates stopped.

### ETA and routing

- ETA uses road distance rather than straight-line distance.
- Routing API failures are handled gracefully.
- Unnecessary routing API calls are avoided.

### WebSockets and authorization

- Location updates are broadcast to the correct vehicle topic.
- Unauthorized users cannot subscribe to another user's vehicle tracking.
- Frontend tracking updates correctly when new events arrive.

## 12. Deliverables

After implementation, provide:

1. Summary of the existing architecture discovered.
2. Explanation of the tracking architecture implemented.
3. List of new and modified backend files.
4. List of new and modified frontend files.
5. Redis key structure and data format.
6. Explanation of historical GPS storage, if implemented.
7. Explanation of road-distance ETA calculation and the routing provider used.
8. Exact logic used for `HALTED` and `LOCATION_STALE`.
9. WebSocket endpoint/topic details.
10. Required environment variables and configuration.
11. External API keys or services that need to be configured.
12. Tests implemented and their results.
13. Any limitations or remaining work.

## 13. Strict Implementation Rules

- Inspect the entire relevant codebase before changing anything.
- Follow the existing project architecture and coding conventions.
- Reuse existing entities, services, repositories, and utilities wherever possible.
- Do not introduce duplicate entities or unnecessary abstractions.
- Do not hardcode API keys, credentials, or environment-specific configuration.
- Do not use straight-line distance as the final ETA calculation.
- Do not treat missing GPS updates as proof that a vehicle is halted.
- Keep `HALTED` and `LOCATION_STALE` as distinct states with the exact 15-minute stale threshold.
- Do not break existing vehicle, driver, trip, or journey functionality.
- Implement proper error handling and logging.
- Do not leave incomplete methods, placeholder implementations, or TODO-only functionality.
- Run the relevant tests and ensure the existing application still builds successfully.

**Most importantly: understand the existing system first, then implement real-time tracking as a proper integration into the current architecture rather than building an isolated tracking module.**