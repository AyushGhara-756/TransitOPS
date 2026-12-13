package in.th.transitops.service;

import in.th.transitops.config.TrackingProperties;
import in.th.transitops.dto.GeoContextDto;
import in.th.transitops.dto.LocationUpdateRequest;
import in.th.transitops.dto.RoutePointDto;
import in.th.transitops.dto.TrackingHistoryPointResponse;
import in.th.transitops.dto.TrackingSnapshotResponse;
import in.th.transitops.entity.TrackingHistoryPoint;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.JourneyProgressStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.enums.VehicleTrackingStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.TrackingHistoryRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.tracking.TrackingStateStore;
import in.th.transitops.tracking.VehicleTrackingState;
import in.th.transitops.utils.GeoUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class TrackingService {

    public static final String TOPIC_PREFIX = "/topic/tracking/";
    private static final Duration MAX_FUTURE_CLOCK_SKEW = Duration.ofMinutes(5);

    private final TrackingStateStore trackingStateStore;
    private final VehicleRepository vehicleRepository;
    private final TripRepository tripRepository;
    private final TrackingHistoryRepository trackingHistoryRepository;
    private final RoutingService routingService;
    private final GeocodingService geocodingService;
    private final TenantContext tenantContext;
    private final TrackingProperties trackingProperties;
    private final SimpMessagingTemplate messagingTemplate;

    private final ConcurrentHashMap<Long, Object> vehicleLocks = new ConcurrentHashMap<>();
    private final ExecutorService geoExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public TrackingSnapshotResponse processLocationUpdate(@Valid LocationUpdateRequest request) {
        return processLocationUpdate(request, tenantContext.currentCompanyId(), Instant.now());
    }

    public TrackingSnapshotResponse processLocationUpdate(
            @Valid LocationUpdateRequest request,
            long companyId,
            Instant serverNow
    ) {
        validateIncomingLocation(request, serverNow);

        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(request.vehicleId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", request.vehicleId()));

        synchronized (lockFor(vehicle.getId())) {
            Trip activeTrip = findActiveTrip(companyId, vehicle.getId()).orElse(null);
            if (activeTrip == null && vehicle.getStatus() != VehicleStatus.ON_TRIP) {
                throw new ConflictException("Vehicle " + vehicle.getRegId() + " is not currently on an active journey");
            }

            VehicleTrackingState state = trackingStateStore.findByVehicleId(vehicle.getId())
                    .filter(existing -> existing.getCompanyId() == companyId)
                    .orElseGet(() -> createInitialState(vehicle, activeTrip, companyId));

            // Keep trip metadata synced in case vehicle started a new trip
            if (activeTrip != null && (state.getTripId() == null || !state.getTripId().equals(activeTrip.getId()))) {
                state = createInitialState(vehicle, activeTrip, companyId);
            }

            Instant lastGpsTs = state.getLastGpsTimestamp();
            if (lastGpsTs != null) {
                if (request.timestamp().isBefore(lastGpsTs)) {
                    throw new BadRequestException(
                            "Out-of-order GPS update rejected: timestamp " + request.timestamp()
                                    + " precedes last recorded timestamp " + lastGpsTs
                    );
                }
                if (request.timestamp().equals(lastGpsTs)) {
                    // Safe idempotent handling for duplicate GPS timestamps
                    applyStaleCheckIfElapsed(state, serverNow);
                    return state.toResponse(trackingProperties.getStaleThresholdMinutes());
                }
            }

            // Update movement / halt status (restoring from LOCATION_STALE cleanly when fresh update arrives)
            updateMovementStatus(state, request);

            state.setLatitude(request.latitude());
            state.setLongitude(request.longitude());
            state.setSpeed(request.speed());
            state.setHeading(request.heading());
            state.setIgnitionStatus(request.ignitionStatus());
            state.setLastGpsTimestamp(request.timestamp());
            state.setLastServerTimestamp(serverNow);

            ensureTripEndpointsResolved(state, activeTrip);
            updateRoadRouteAndEta(state, activeTrip, serverNow);
            updateJourneyProgress(state);

            if (state.getGeoContext() == null) {
                state.setGeoContext(new GeoContextDto(
                        null, null, null, state.getOrigin(), state.getDestination()
                ));
            }

            trackingStateStore.save(state);
            persistHistoryIfNeeded(state, serverNow);

            TrackingSnapshotResponse snapshot = state.toResponse(trackingProperties.getStaleThresholdMinutes());
            publishSnapshot(snapshot);

            triggerAsyncGeoContextRefresh(state, serverNow);
            return snapshot;
        }
    }

    public TrackingSnapshotResponse getVehicleTracking(long vehicleId) {
        long companyId = tenantContext.currentCompanyId();
        return getVehicleTracking(vehicleId, companyId, Instant.now());
    }

    public TrackingSnapshotResponse getVehicleTracking(long vehicleId, long companyId, Instant now) {
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", vehicleId));

        synchronized (lockFor(vehicleId)) {
            Optional<VehicleTrackingState> existing = trackingStateStore.findByVehicleId(vehicleId)
                    .filter(s -> s.getCompanyId() == companyId);
            if (existing.isPresent()) {
                VehicleTrackingState state = existing.get();
                boolean transitionedToStale = applyStaleCheckIfElapsed(state, now);
                if (transitionedToStale) {
                    trackingStateStore.save(state);
                    TrackingSnapshotResponse staleSnapshot = state.toResponse(trackingProperties.getStaleThresholdMinutes());
                    publishSnapshot(staleSnapshot);
                    return staleSnapshot;
                }
                return state.toResponse(trackingProperties.getStaleThresholdMinutes());
            }

            Trip activeTrip = findActiveTrip(companyId, vehicleId).orElse(null);
            if (activeTrip == null && vehicle.getStatus() != VehicleStatus.ON_TRIP) {
                throw new ResourceNotFoundException("TrackingState", vehicleId);
            }

            VehicleTrackingState seeded = initializeOnTripDispatchInternal(vehicle, activeTrip, companyId, now);
            return seeded.toResponse(trackingProperties.getStaleThresholdMinutes());
        }
    }

    public TrackingSnapshotResponse getTripTracking(long tripId) {
        long companyId = tenantContext.currentCompanyId();
        Trip trip = tripRepository.findByIdAndCompanyId(tripId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", tripId));
        long vehicleId = resolveVehicleId(trip);
        return getVehicleTracking(vehicleId, companyId, Instant.now());
    }

    public List<TrackingHistoryPointResponse> getTripHistory(long tripId) {
        long companyId = tenantContext.currentCompanyId();
        tripRepository.findByIdAndCompanyId(tripId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", tripId));
        return trackingHistoryRepository.findByCompanyIdAndTripIdOrderByGpsTimestampAsc(companyId, tripId).stream()
                .map(TrackingHistoryPointResponse::fromEntity)
                .toList();
    }

    public List<TrackingSnapshotResponse> getActiveCompanyTracking() {
        long companyId = tenantContext.currentCompanyId();
        Instant now = Instant.now();
        long staleMinutes = trackingProperties.getStaleThresholdMinutes();
        return trackingStateStore.findAllActiveByCompanyId(companyId).stream()
                .map(state -> {
                    synchronized (lockFor(state.getVehicleId())) {
                        if (applyStaleCheckIfElapsed(state, now)) {
                            trackingStateStore.save(state);
                            publishSnapshot(state.toResponse(staleMinutes));
                        }
                        return state.toResponse(staleMinutes);
                    }
                })
                .toList();
    }

    public Optional<Instant> getCachedEtaIfPresent(long vehicleId, long companyId) {
        return trackingStateStore.findByVehicleId(vehicleId)
                .filter(s -> s.getCompanyId() == companyId)
                .map(VehicleTrackingState::getEta);
    }

    public void initializeOnTripDispatch(Trip trip, Vehicle vehicle) {
        if (trip == null || vehicle == null) {
            return;
        }
        synchronized (lockFor(vehicle.getId())) {
            initializeOnTripDispatchInternal(vehicle, trip, trip.getCompanyId(), Instant.now());
        }
    }

    public void finalizeOnTripEnd(Trip trip, Vehicle vehicle, boolean completed) {
        if (vehicle == null) {
            return;
        }
        synchronized (lockFor(vehicle.getId())) {
            trackingStateStore.findByVehicleId(vehicle.getId()).ifPresent(state -> {
                if (completed) {
                    state.setJourneyProgressStatus(JourneyProgressStatus.ARRIVED);
                    state.setRemainingDistanceKm(0.0);
                    state.setEta(Instant.now());
                    publishSnapshot(state.toResponse(trackingProperties.getStaleThresholdMinutes()));
                }
                trackingStateStore.deleteByVehicleId(vehicle.getId());
            });
        }
    }

    @Scheduled(fixedDelayString = "${app.tracking.stale-check-interval-ms:30000}")
    public void scheduledStaleCheck() {
        checkStaleVehicles(Instant.now());
    }

    public void checkStaleVehicles(Instant now) {
        long staleMinutes = trackingProperties.getStaleThresholdMinutes();
        for (Long vehicleId : trackingStateStore.getActiveVehicleIds()) {
            synchronized (lockFor(vehicleId)) {
                trackingStateStore.findByVehicleId(vehicleId).ifPresent(state -> {
                    if (applyStaleCheckIfElapsed(state, now)) {
                        trackingStateStore.save(state);
                        publishSnapshot(state.toResponse(staleMinutes));
                        log.info("Vehicle {} marked LOCATION_STALE after {}+ minutes without GPS updates",
                                vehicleId, staleMinutes);
                    }
                });
            }
        }
    }

    private VehicleTrackingState initializeOnTripDispatchInternal(
            Vehicle vehicle,
            Trip trip,
            long companyId,
            Instant now
    ) {
        VehicleTrackingState state = createInitialState(vehicle, trip, companyId);
        ensureTripEndpointsResolved(state, trip);
        if (state.getOriginLat() != null && state.getOriginLon() != null) {
            state.setLatitude(state.getOriginLat());
            state.setLongitude(state.getOriginLon());
        }
        state.setLastServerTimestamp(now);
        updateRoadRouteAndEta(state, trip, now);
        state.setGeoContext(new GeoContextDto(null, null, null, state.getOrigin(), state.getDestination()));
        trackingStateStore.save(state);
        publishSnapshot(state.toResponse(trackingProperties.getStaleThresholdMinutes()));
        return state;
    }

    private VehicleTrackingState createInitialState(Vehicle vehicle, Trip trip, long companyId) {
        VehicleTrackingState state = new VehicleTrackingState();
        state.setVehicleId(vehicle.getId());
        state.setCompanyId(companyId);
        state.setVehicleRegId(vehicle.getRegId());
        state.setVehicleModel(vehicle.getModel());
        state.setTrackingStatus(VehicleTrackingStatus.MOVING);
        state.setJourneyProgressStatus(JourneyProgressStatus.DEPARTED);
        if (trip != null) {
            state.setTripId(trip.getId());
            state.setOrigin(trip.getSource());
            state.setDestination(trip.getDestination());
            state.setOriginLat(trip.getOriginLat());
            state.setOriginLon(trip.getOriginLon());
            state.setDestinationLat(trip.getDestinationLat());
            state.setDestinationLon(trip.getDestinationLon());
            if (trip.getPlannedDistance() != null && trip.getPlannedDistance().signum() > 0) {
                state.setTotalRouteDistanceKm(trip.getPlannedDistance().doubleValue());
                state.setRemainingDistanceKm(trip.getPlannedDistance().doubleValue());
            }
        }
        return state;
    }

    private void validateIncomingLocation(LocationUpdateRequest request, Instant serverNow) {
        if (request == null || request.vehicleId() == null) {
            throw new BadRequestException("Vehicle ID is required");
        }
        if (request.latitude() == null || !Double.isFinite(request.latitude())
                || request.latitude() < -90.0 || request.latitude() > 90.0) {
            throw new BadRequestException("Latitude must be a valid coordinate between -90 and 90");
        }
        if (request.longitude() == null || !Double.isFinite(request.longitude())
                || request.longitude() < -180.0 || request.longitude() > 180.0) {
            throw new BadRequestException("Longitude must be a valid coordinate between -180 and 180");
        }
        if (request.speed() == null || !Double.isFinite(request.speed()) || request.speed() < 0.0 || request.speed() > 300.0) {
            throw new BadRequestException("Speed must be between 0 and 300 km/h");
        }
        if (request.heading() != null && (!Double.isFinite(request.heading()) || request.heading() < 0.0 || request.heading() > 360.0)) {
            throw new BadRequestException("Heading must be between 0 and 360 degrees");
        }
        if (request.timestamp() == null || request.timestamp().isAfter(serverNow.plus(MAX_FUTURE_CLOCK_SKEW))) {
            throw new BadRequestException("GPS timestamp is invalid or too far in the future");
        }
    }

    private void updateMovementStatus(VehicleTrackingState state, LocationUpdateRequest request) {
        TrackingProperties.HaltProperties halt = trackingProperties.getHalt();

        // A vehicle recovering from LOCATION_STALE immediately exits stale status and restarts halt evaluation cleanly
        if (state.getTrackingStatus() == VehicleTrackingStatus.LOCATION_STALE) {
            state.setTrackingStatus(VehicleTrackingStatus.MOVING);
            state.setConsecutiveStationaryCount(0);
            state.setStationaryAnchorLat(null);
            state.setStationaryAnchorLon(null);
            state.setStationarySince(null);
        }

        double speed = request.speed();
        double lat = request.latitude();
        double lon = request.longitude();

        if (state.getTrackingStatus() == VehicleTrackingStatus.HALTED) {
            double movedFromAnchor = (state.getStationaryAnchorLat() != null && state.getStationaryAnchorLon() != null)
                    ? GeoUtils.haversineMeters(state.getStationaryAnchorLat(), state.getStationaryAnchorLon(), lat, lon)
                    : 0.0;
            // Hysteresis: remain HALTED unless speed or displacement clears resume thresholds
            if (speed >= halt.getResumeSpeedKmh() || movedFromAnchor >= halt.getResumeDistanceMeters()) {
                state.setTrackingStatus(VehicleTrackingStatus.MOVING);
                state.setConsecutiveStationaryCount(0);
                state.setStationaryAnchorLat(null);
                state.setStationaryAnchorLon(null);
                state.setStationarySince(null);
            }
            return;
        }

        if (speed <= halt.getMaxSpeedKmh()) {
            if (state.getStationaryAnchorLat() == null || state.getStationaryAnchorLon() == null) {
                state.setStationaryAnchorLat(lat);
                state.setStationaryAnchorLon(lon);
                state.setStationarySince(request.timestamp());
                state.setConsecutiveStationaryCount(1);
            } else {
                double driftMeters = GeoUtils.haversineMeters(
                        state.getStationaryAnchorLat(), state.getStationaryAnchorLon(), lat, lon);
                if (driftMeters <= halt.getRadiusMeters()) {
                    state.setConsecutiveStationaryCount(state.getConsecutiveStationaryCount() + 1);
                } else {
                    // Slow creep past drift radius — reset stationary anchor rather than accumulating halt
                    state.setStationaryAnchorLat(lat);
                    state.setStationaryAnchorLon(lon);
                    state.setStationarySince(request.timestamp());
                    state.setConsecutiveStationaryCount(1);
                }
            }
            if (state.getConsecutiveStationaryCount() >= halt.getMinConsecutiveUpdates()) {
                state.setTrackingStatus(VehicleTrackingStatus.HALTED);
            }
        } else {
            state.setTrackingStatus(VehicleTrackingStatus.MOVING);
            state.setConsecutiveStationaryCount(0);
            state.setStationaryAnchorLat(null);
            state.setStationaryAnchorLon(null);
            state.setStationarySince(null);
        }
    }

    private boolean applyStaleCheckIfElapsed(VehicleTrackingState state, Instant now) {
        if (state.getLastServerTimestamp() == null) {
            return false;
        }
        Duration elapsed = Duration.between(state.getLastServerTimestamp(), now);
        Duration threshold = Duration.ofMinutes(trackingProperties.getStaleThresholdMinutes());
        if (elapsed.compareTo(threshold) >= 0 && state.getTrackingStatus() != VehicleTrackingStatus.LOCATION_STALE) {
            // Mutually exclusive: LOCATION_STALE supersedes MOVING and HALTED
            state.setTrackingStatus(VehicleTrackingStatus.LOCATION_STALE);
            state.setConsecutiveStationaryCount(0);
            state.setStationaryAnchorLat(null);
            state.setStationaryAnchorLon(null);
            state.setStationarySince(null);
            return true;
        }
        return false;
    }

    private void ensureTripEndpointsResolved(VehicleTrackingState state, Trip activeTrip) {
        if (state.getOriginLat() == null || state.getOriginLon() == null) {
            geocodingService.resolvePlaceCoordinates(state.getOrigin()).ifPresent(pt -> {
                state.setOriginLat(pt.lat());
                state.setOriginLon(pt.lon());
            });
        }
        if (state.getDestinationLat() == null || state.getDestinationLon() == null) {
            geocodingService.resolvePlaceCoordinates(state.getDestination()).ifPresent(pt -> {
                state.setDestinationLat(pt.lat());
                state.setDestinationLon(pt.lon());
            });
        }
        if (activeTrip != null) {
            boolean tripChanged = false;
            if (activeTrip.getOriginLat() == null && state.getOriginLat() != null) {
                activeTrip.setOriginLat(state.getOriginLat());
                activeTrip.setOriginLon(state.getOriginLon());
                tripChanged = true;
            }
            if (activeTrip.getDestinationLat() == null && state.getDestinationLat() != null) {
                activeTrip.setDestinationLat(state.getDestinationLat());
                activeTrip.setDestinationLon(state.getDestinationLon());
                tripChanged = true;
            }
            if (tripChanged) {
                tripRepository.save(activeTrip);
            }
        }
    }

    private void updateRoadRouteAndEta(VehicleTrackingState state, Trip activeTrip, Instant now) {
        if (state.getDestinationLat() == null || state.getDestinationLon() == null) {
            // Without destination coordinates, retain trip's planned distance as fallback estimate
            if (activeTrip != null && activeTrip.getPlannedDistance() != null
                    && activeTrip.getPlannedDistance().compareTo(BigDecimal.ZERO) > 0) {
                double plannedKm = activeTrip.getPlannedDistance().doubleValue();
                if (state.getRemainingDistanceKm() == null) {
                    state.setRemainingDistanceKm(plannedKm);
                }
                state.setRouteFallback(true);
                state.setEta(routingService.estimateEta(state.getRemainingDistanceKm(), state.getSpeed(), null, now));
            }
            return;
        }

        double currentLat = state.getLatitude();
        double currentLon = state.getLongitude();
        if (currentLat == 0.0 && currentLon == 0.0 && state.getOriginLat() != null && state.getOriginLon() != null) {
            currentLat = state.getOriginLat();
            currentLon = state.getOriginLon();
        }

        boolean needsRecalc = state.getLastRouteCalculatedAt() == null;
        if (!needsRecalc && state.getLastRouteCalcLat() != null && state.getLastRouteCalcLon() != null) {
            double movedSinceCalc = GeoUtils.haversineMeters(
                    state.getLastRouteCalcLat(), state.getLastRouteCalcLon(), currentLat, currentLon);
            long secondsSinceCalc = Duration.between(state.getLastRouteCalculatedAt(), now).getSeconds();
            TrackingProperties.RoutingProperties routing = trackingProperties.getRouting();
            needsRecalc = movedSinceCalc >= routing.getRecalcMinDistanceMeters()
                    && secondsSinceCalc >= routing.getRecalcMinIntervalSeconds();
        }

        if (needsRecalc) {
            Optional<RoutingService.RoadRoute> roadRoute = routingService.getRoadRoute(
                    currentLat, currentLon, state.getDestinationLat(), state.getDestinationLon());
            if (roadRoute.isPresent()) {
                RoutingService.RoadRoute route = roadRoute.get();
                state.setRemainingDistanceKm(round2(route.distanceKm()));
                if (state.getTotalRouteDistanceKm() == null || route.distanceKm() > state.getTotalRouteDistanceKm()) {
                    state.setTotalRouteDistanceKm(round2(route.distanceKm()));
                }
                state.setRoutePolyline(route.polyline());
                state.setRouteFallback(false);
                state.setLastRouteCalculatedAt(now);
                state.setLastRouteCalcLat(currentLat);
                state.setLastRouteCalcLon(currentLon);
                state.setEta(routingService.estimateEta(
                        route.distanceKm(), state.getSpeed(), route.durationSeconds(), now));
                return;
            }

            // OSRM unavailable/failed: retain last cached road distance or planned distance (never raw Haversine as final distance)
            state.setRouteFallback(true);
            state.setLastRouteCalculatedAt(now);
            state.setLastRouteCalcLat(currentLat);
            state.setLastRouteCalcLon(currentLon);
            if (state.getRemainingDistanceKm() == null
                    && activeTrip != null
                    && activeTrip.getPlannedDistance() != null
                    && activeTrip.getPlannedDistance().signum() > 0) {
                state.setRemainingDistanceKm(activeTrip.getPlannedDistance().doubleValue());
            }
            if (state.getRemainingDistanceKm() != null) {
                state.setEta(routingService.estimateEta(state.getRemainingDistanceKm(), state.getSpeed(), null, now));
            }
        } else if (state.getRemainingDistanceKm() != null) {
            // Re-estimate ETA using existing road distance and latest speed without hitting routing API
            state.setEta(routingService.estimateEta(state.getRemainingDistanceKm(), state.getSpeed(), null, now));
        }
    }

    private void updateJourneyProgress(VehicleTrackingState state) {
        Double remaining = state.getRemainingDistanceKm();
        Double total = state.getTotalRouteDistanceKm();
        TrackingProperties.ProgressProperties progress = trackingProperties.getProgress();

        if (remaining != null && remaining <= progress.getArrivedThresholdKm()) {
            state.setJourneyProgressStatus(JourneyProgressStatus.ARRIVED);
            return;
        }
        if (remaining != null && total != null && total > 0) {
            double ratioCompleted = 1.0 - Math.min(1.0, Math.max(0.0, remaining / total));
            if (remaining <= progress.getApproachingThresholdKm() || ratioCompleted >= 0.85) {
                state.setJourneyProgressStatus(JourneyProgressStatus.APPROACHING_DESTINATION);
            } else if (ratioCompleted >= 0.45) {
                state.setJourneyProgressStatus(JourneyProgressStatus.HALFWAY);
            } else if (ratioCompleted >= 0.05 || state.getLastGpsTimestamp() != null) {
                state.setJourneyProgressStatus(JourneyProgressStatus.IN_TRANSIT);
            } else {
                state.setJourneyProgressStatus(JourneyProgressStatus.DEPARTED);
            }
        } else if (state.getLastGpsTimestamp() != null) {
            state.setJourneyProgressStatus(JourneyProgressStatus.IN_TRANSIT);
        } else {
            state.setJourneyProgressStatus(JourneyProgressStatus.DEPARTED);
        }
    }

    private void persistHistoryIfNeeded(VehicleTrackingState state, Instant now) {
        if (!trackingProperties.getHistory().isEnabled() || state.getTripId() == null || state.getLastGpsTimestamp() == null) {
            return;
        }
        long tripId = state.getTripId();
        long companyId = state.getCompanyId();
        if (trackingHistoryRepository.existsByTripIdAndGpsTimestamp(tripId, state.getLastGpsTimestamp())) {
            return;
        }

        Optional<TrackingHistoryPoint> lastSavedOpt =
                trackingHistoryRepository.findFirstByCompanyIdAndTripIdOrderByGpsTimestampDesc(companyId, tripId);
        if (lastSavedOpt.isPresent()) {
            TrackingHistoryPoint lastSaved = lastSavedOpt.get();
            if (state.getLastGpsTimestamp().isBefore(lastSaved.getGpsTimestamp())) {
                return;
            }
            long elapsedSec = Duration.between(lastSaved.getGpsTimestamp(), state.getLastGpsTimestamp()).getSeconds();
            double movedMeters = GeoUtils.haversineMeters(
                    lastSaved.getLatitude(), lastSaved.getLongitude(),
                    state.getLatitude(), state.getLongitude());
            boolean statusChanged = lastSaved.getTrackingStatus() != state.getTrackingStatus();
            if (!statusChanged
                    && elapsedSec < trackingProperties.getHistory().getMinIntervalSeconds()
                    && movedMeters < trackingProperties.getHistory().getMinDistanceMeters()) {
                return;
            }
        }

        TrackingHistoryPoint point = new TrackingHistoryPoint();
        point.setCompanyId(companyId);
        point.setVehicleId(state.getVehicleId());
        point.setTripId(tripId);
        point.setLatitude(state.getLatitude());
        point.setLongitude(state.getLongitude());
        point.setSpeed(state.getSpeed());
        point.setHeading(state.getHeading());
        point.setIgnitionStatus(state.getIgnitionStatus());
        point.setTrackingStatus(state.getTrackingStatus());
        point.setJourneyProgressStatus(state.getJourneyProgressStatus());
        point.setRemainingDistanceKm(state.getRemainingDistanceKm());
        point.setGpsTimestamp(state.getLastGpsTimestamp());
        point.setRecordedAt(now);
        try {
            trackingHistoryRepository.save(point);
        } catch (DuplicateKeyException ignored) {
            // Duplicate point concurrently inserted — safe to ignore
        }
    }

    private void triggerAsyncGeoContextRefresh(VehicleTrackingState state, Instant now) {
        TrackingProperties.GeocodingProperties geoProps = trackingProperties.getGeocoding();
        boolean needsGeo = state.getLastGeoLookupAt() == null;
        if (!needsGeo && state.getLastGeoLat() != null && state.getLastGeoLon() != null) {
            double moved = GeoUtils.haversineMeters(
                    state.getLastGeoLat(), state.getLastGeoLon(), state.getLatitude(), state.getLongitude());
            long elapsedSec = Duration.between(state.getLastGeoLookupAt(), now).getSeconds();
            needsGeo = moved >= geoProps.getReverseMinDistanceMeters()
                    && elapsedSec >= geoProps.getReverseMinIntervalSeconds();
        }
        if (!needsGeo) {
            return;
        }

        long vehicleId = state.getVehicleId();
        long companyId = state.getCompanyId();
        double lat = state.getLatitude();
        double lon = state.getLongitude();
        String origin = state.getOrigin();
        String destination = state.getDestination();

        CompletableFuture.runAsync(() -> {
            try {
                GeoContextDto resolved = geocodingService.reverseGeocode(lat, lon, origin, destination);
                synchronized (lockFor(vehicleId)) {
                    trackingStateStore.findByVehicleId(vehicleId)
                            .filter(latest -> latest.getCompanyId() == companyId)
                            .ifPresent(latest -> {
                                latest.setGeoContext(resolved);
                                latest.setLastGeoLookupAt(Instant.now());
                                latest.setLastGeoLat(lat);
                                latest.setLastGeoLon(lon);
                                trackingStateStore.save(latest);
                                publishSnapshot(latest.toResponse(trackingProperties.getStaleThresholdMinutes()));
                            });
                }
            } catch (Exception ex) {
                log.debug("Async reverse geocoding skipped for vehicle {}: {}", vehicleId, ex.getMessage());
            }
        }, geoExecutor);
    }

    private void publishSnapshot(TrackingSnapshotResponse snapshot) {
        try {
            messagingTemplate.convertAndSend(TOPIC_PREFIX + snapshot.vehicleId(), snapshot);
        } catch (Exception ex) {
            log.warn("WebSocket publish failed for vehicle {}: {}", snapshot.vehicleId(), ex.getMessage());
        }
    }

    private Optional<Trip> findActiveTrip(long companyId, long vehicleId) {
        Optional<Trip> direct = tripRepository.findFirstByCompanyIdAndVehicleIdAndLifecycleOrderByIdDesc(
                companyId, vehicleId, TripLifecycle.DISPATCHED);
        if (direct.isPresent()) {
            return direct;
        }
        return tripRepository.findByCompanyIdAndLifecycle(companyId, TripLifecycle.DISPATCHED).stream()
                .filter(t -> resolveVehicleId(t) == vehicleId)
                .findFirst();
    }

    private long resolveVehicleId(Trip trip) {
        if (trip.getVehicleId() != 0L) {
            return trip.getVehicleId();
        }
        return trip.getVehicle() != null ? trip.getVehicle().getId() : 0L;
    }

    private Object lockFor(long vehicleId) {
        return vehicleLocks.computeIfAbsent(vehicleId, id -> new Object());
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
