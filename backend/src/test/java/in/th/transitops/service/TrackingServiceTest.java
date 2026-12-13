package in.th.transitops.service;

import in.th.transitops.config.TrackingProperties;
import in.th.transitops.dto.GeoContextDto;
import in.th.transitops.dto.LocationUpdateRequest;
import in.th.transitops.dto.RoutePointDto;
import in.th.transitops.dto.TrackingSnapshotResponse;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.JourneyProgressStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.enums.VehicleTrackingStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.repos.TrackingHistoryRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.tracking.InMemoryTrackingStateStore;
import in.th.transitops.tracking.TrackingStateStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atMostOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrackingServiceTest {

    private static final long COMPANY_ID = 1L;
    private static final long VEHICLE_ID = 10L;
    private static final long TRIP_ID = 100L;

    private TrackingStateStore trackingStateStore;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private TripRepository tripRepository;
    @Mock
    private TrackingHistoryRepository trackingHistoryRepository;
    @Mock
    private RoutingService routingService;
    @Mock
    private GeocodingService geocodingService;
    @Mock
    private TenantContext tenantContext;
    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private TrackingProperties properties;
    private TrackingService trackingService;
    private Vehicle vehicle;
    private Trip trip;

    @BeforeEach
    void setUp() {
        trackingStateStore = new InMemoryTrackingStateStore();
        properties = new TrackingProperties();
        properties.getGeocoding().setEnabled(false);

        lenient().when(tenantContext.currentCompanyId()).thenReturn(COMPANY_ID);
        lenient().when(geocodingService.resolvePlaceCoordinates("Bengaluru"))
                .thenReturn(Optional.of(new RoutePointDto(12.9716, 77.5946)));
        lenient().when(geocodingService.resolvePlaceCoordinates("Chennai"))
                .thenReturn(Optional.of(new RoutePointDto(13.0827, 80.2707)));
        lenient().when(geocodingService.reverseGeocode(anyDouble(), anyDouble(), anyString(), anyString()))
                .thenReturn(new GeoContextDto("Bengaluru", "Bengaluru Urban", "NH 44", "Bengaluru", "Chennai"));
        lenient().when(routingService.estimateEta(anyDouble(), anyDouble(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> {
                    double km = inv.getArgument(0);
                    Instant ref = inv.getArgument(3);
                    return ref.plusSeconds(Math.round((km / 50.0) * 3600.0));
                });

        trackingService = new TrackingService(
                trackingStateStore,
                vehicleRepository,
                tripRepository,
                trackingHistoryRepository,
                routingService,
                geocodingService,
                tenantContext,
                properties,
                messagingTemplate
        );

        vehicle = new Vehicle();
        vehicle.setId(VEHICLE_ID);
        vehicle.setCompanyId(COMPANY_ID);
        vehicle.setRegId("KA-01-AB-1234");
        vehicle.setModel("Tata Ace");
        vehicle.setStatus(VehicleStatus.ON_TRIP);

        Driver driver = new Driver();
        driver.setId(5L);
        driver.setName("Ravi Kumar");

        trip = new Trip();
        trip.setId(TRIP_ID);
        trip.setCompanyId(COMPANY_ID);
        trip.setSource("Bengaluru");
        trip.setDestination("Chennai");
        trip.setVehicle(vehicle);
        trip.setDriver(driver);
        trip.setWeight(new BigDecimal("500"));
        trip.setPlannedDistance(new BigDecimal("350"));
        trip.setLifecycle(TripLifecycle.DISPATCHED);
        trip.setOriginLat(12.9716);
        trip.setOriginLon(77.5946);
        trip.setDestinationLat(13.0827);
        trip.setDestinationLon(80.2707);

        lenient().when(vehicleRepository.findByIdAndCompanyId(VEHICLE_ID, COMPANY_ID)).thenReturn(Optional.of(vehicle));
        lenient().when(tripRepository.findFirstByCompanyIdAndVehicleIdAndLifecycleOrderByIdDesc(
                COMPANY_ID, VEHICLE_ID, TripLifecycle.DISPATCHED)).thenReturn(Optional.of(trip));
    }

    @Test
    void validLocationUpdateStoresLatestStateInRedisAndBroadcastsToVehicleTopic() {
        Instant t0 = Instant.parse("2026-12-13T08:00:00Z");
        when(routingService.getRoadRoute(12.9750, 77.6100, 13.0827, 80.2707))
                .thenReturn(Optional.of(new RoutingService.RoadRoute(
                        340.5, 24500.0, List.of(new RoutePointDto(12.9750, 77.6100), new RoutePointDto(13.0827, 80.2707))
                )));

        TrackingSnapshotResponse response = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9750, 77.6100, 58.0, t0, 90.0, true),
                COMPANY_ID,
                t0
        );

        assertThat(response.vehicleId()).isEqualTo(VEHICLE_ID);
        assertThat(response.trackingStatus()).isEqualTo(VehicleTrackingStatus.MOVING);
        assertThat(response.remainingDistanceKm()).isEqualTo(340.5);
        assertThat(response.routeFallback()).isFalse();
        assertThat(response.eta()).isAfter(t0);
        assertThat(trackingStateStore.findByVehicleId(VEHICLE_ID)).isPresent();
        assertThat(trackingStateStore.findByVehicleId(VEHICLE_ID).get().getLatitude()).isEqualTo(12.9750);

        verify(messagingTemplate).convertAndSend(eq("/topic/tracking/" + VEHICLE_ID), eq(response));
    }

    @Test
    void invalidCoordinatesAreRejected() {
        Instant t0 = Instant.parse("2026-12-13T08:00:00Z");
        assertThrows(BadRequestException.class, () -> trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 95.0, 77.6100, 40.0, t0, 90.0, true),
                COMPANY_ID, t0));
        assertThrows(BadRequestException.class, () -> trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9, -185.0, 40.0, t0, 90.0, true),
                COMPANY_ID, t0));
    }

    @Test
    void outOfOrderUpdatesAreRejectedAndDoNotOverwriteNewerState() {
        Instant tNew = Instant.parse("2026-12-13T08:10:00Z");
        Instant tOld = Instant.parse("2026-12-13T08:05:00Z");
        when(routingService.getRoadRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Optional.of(new RoutingService.RoadRoute(300.0, 21000.0, List.of())));

        trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9900, 77.7000, 55.0, tNew, 90.0, true),
                COMPANY_ID, tNew);

        assertThrows(BadRequestException.class, () -> trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9716, 77.5946, 20.0, tOld, 90.0, true),
                COMPANY_ID, tNew.plusSeconds(5)));

        assertThat(trackingStateStore.findByVehicleId(VEHICLE_ID).orElseThrow().getLatitude()).isEqualTo(12.9900);
    }

    @Test
    void updatesForInactiveVehicleWithoutActiveTripAreRejected() {
        vehicle.setStatus(VehicleStatus.AVAILABLE);
        when(tripRepository.findFirstByCompanyIdAndVehicleIdAndLifecycleOrderByIdDesc(
                COMPANY_ID, VEHICLE_ID, TripLifecycle.DISPATCHED)).thenReturn(Optional.empty());
        when(tripRepository.findByCompanyIdAndLifecycle(COMPANY_ID, TripLifecycle.DISPATCHED)).thenReturn(List.of());

        Instant t0 = Instant.parse("2026-12-13T08:00:00Z");
        assertThrows(ConflictException.class, () -> trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9750, 77.6100, 50.0, t0, 90.0, true),
                COMPANY_ID, t0));
    }

    @Test
    void freshMovingUpdatesNeverProduceHalted() {
        Instant t = Instant.parse("2026-12-13T08:00:00Z");
        when(routingService.getRoadRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Optional.of(new RoutingService.RoadRoute(300.0, 21000.0, List.of())));

        for (int i = 0; i < 4; i++) {
            TrackingSnapshotResponse res = trackingService.processLocationUpdate(
                    new LocationUpdateRequest(VEHICLE_ID, 12.9716 + i * 0.005, 77.5946 + i * 0.005, 52.0,
                            t.plusSeconds(i * 15L), 85.0, true),
                    COMPANY_ID, t.plusSeconds(i * 15L));
            assertThat(res.trackingStatus()).isEqualTo(VehicleTrackingStatus.MOVING);
        }
    }

    @Test
    void consecutiveStationaryUpdatesWithMinorGpsDriftProduceHaltedAndResumesOnMovement() {
        Instant t = Instant.parse("2026-12-13T08:00:00Z");
        when(routingService.getRoadRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Optional.of(new RoutingService.RoadRoute(200.0, 14000.0, List.of())));

        // Ping 1: stationary -> NOT halted on single update
        TrackingSnapshotResponse r1 = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.98000, 77.65000, 1.0, t, 0.0, true),
                COMPANY_ID, t);
        assertThat(r1.trackingStatus()).isEqualTo(VehicleTrackingStatus.MOVING);

        // Ping 2: slight ~10m GPS drift, still stationary -> NOT halted yet (min 3)
        TrackingSnapshotResponse r2 = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.98008, 77.65005, 1.5, t.plusSeconds(20), 0.0, true),
                COMPANY_ID, t.plusSeconds(20));
        assertThat(r2.trackingStatus()).isEqualTo(VehicleTrackingStatus.MOVING);

        // Ping 3: slight ~15m drift within 35m radius -> confirmed HALTED
        TrackingSnapshotResponse r3 = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.98012, 77.65009, 0.5, t.plusSeconds(40), 0.0, false),
                COMPANY_ID, t.plusSeconds(40));
        assertThat(r3.trackingStatus()).isEqualTo(VehicleTrackingStatus.HALTED);

        // Ping 4: minor 18m GPS drift with low speed (< 5 km/h) -> stays HALTED (no flip-flop)
        TrackingSnapshotResponse r4 = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.98015, 77.65010, 2.0, t.plusSeconds(60), 0.0, false),
                COMPANY_ID, t.plusSeconds(60));
        assertThat(r4.trackingStatus()).isEqualTo(VehicleTrackingStatus.HALTED);

        // Ping 5: vehicle accelerates -> resumes MOVING
        TrackingSnapshotResponse r5 = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.98100, 77.65200, 42.0, t.plusSeconds(80), 90.0, true),
                COMPANY_ID, t.plusSeconds(80));
        assertThat(r5.trackingStatus()).isEqualTo(VehicleTrackingStatus.MOVING);
    }

    @Test
    void staleDetectionUsesExact15MinuteThresholdAndOverridesHaltedMutuallyExclusively() {
        Instant t = Instant.parse("2026-12-13T08:00:00Z");
        when(routingService.getRoadRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Optional.of(new RoutingService.RoadRoute(150.0, 10800.0, List.of())));

        // Put vehicle into HALTED state
        trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9800, 77.6500, 0.0, t, 0.0, false), COMPANY_ID, t);
        trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9800, 77.6500, 0.0, t.plusSeconds(10), 0.0, false), COMPANY_ID, t.plusSeconds(10));
        TrackingSnapshotResponse halted = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9800, 77.6500, 0.0, t.plusSeconds(20), 0.0, false), COMPANY_ID, t.plusSeconds(20));
        assertThat(halted.trackingStatus()).isEqualTo(VehicleTrackingStatus.HALTED);

        // 14 minutes 59 seconds after last update -> STILL HALTED, NOT stale
        Instant lastUpdateServer = t.plusSeconds(20);
        trackingService.checkStaleVehicles(lastUpdateServer.plusSeconds(14 * 60 + 59));
        assertThat(trackingStateStore.findByVehicleId(VEHICLE_ID).orElseThrow().getTrackingStatus())
                .isEqualTo(VehicleTrackingStatus.HALTED);

        // Exactly 15 minutes after last update -> transitions from HALTED to LOCATION_STALE
        trackingService.checkStaleVehicles(lastUpdateServer.plusSeconds(15 * 60));
        TrackingSnapshotResponse staleView = trackingService.getVehicleTracking(VEHICLE_ID, COMPANY_ID, lastUpdateServer.plusSeconds(15 * 60));
        assertThat(staleView.trackingStatus()).isEqualTo(VehicleTrackingStatus.LOCATION_STALE);
        assertThat(staleView.stale()).isTrue();
        assertThat(staleView.staleMessage()).contains("15+ minutes");

        // New valid update restores normal tracking (MOVING) even if speed is low on recovery ping
        Instant recoveryTime = lastUpdateServer.plusSeconds(16 * 60);
        TrackingSnapshotResponse recovered = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9805, 77.6510, 25.0, recoveryTime, 90.0, true),
                COMPANY_ID, recoveryTime);
        assertThat(recovered.trackingStatus()).isEqualTo(VehicleTrackingStatus.MOVING);
        assertThat(recovered.stale()).isFalse();
    }

    @Test
    void etaUsesRoadDistanceAndAvoidsUnnecessaryRoutingCallsAndHandlesFailuresGracefully() {
        Instant t0 = Instant.parse("2026-12-13T08:00:00Z");
        // Straight-line between ~12.97,77.59 and 13.08,80.27 is ~290 km, simulate longer road route 412.0 km
        when(routingService.getRoadRoute(12.9716, 77.5946, 13.0827, 80.2707))
                .thenReturn(Optional.of(new RoutingService.RoadRoute(412.0, 28000.0, List.of())));

        TrackingSnapshotResponse first = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9716, 77.5946, 60.0, t0, 90.0, true),
                COMPANY_ID, t0);
        assertThat(first.remainingDistanceKm()).isEqualTo(412.0);
        assertThat(first.journeyProgressStatus()).isEqualTo(JourneyProgressStatus.IN_TRANSIT);

        // Two rapid updates 100m apart within 20s -> should NOT trigger new OSRM routing call
        trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9720, 77.5950, 62.0, t0.plusSeconds(10), 90.0, true),
                COMPANY_ID, t0.plusSeconds(10));
        trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 12.9724, 77.5954, 61.0, t0.plusSeconds(20), 90.0, true),
                COMPANY_ID, t0.plusSeconds(20));

        verify(routingService, atMostOnce()).getRoadRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble());

        // Move > 500m after > 60s when OSRM fails -> gracefully falls back without throwing
        when(routingService.getRoadRoute(13.0100, 77.6500, 13.0827, 80.2707)).thenReturn(Optional.empty());
        TrackingSnapshotResponse fallbackRes = trackingService.processLocationUpdate(
                new LocationUpdateRequest(VEHICLE_ID, 13.0100, 77.6500, 65.0, t0.plusSeconds(90), 90.0, true),
                COMPANY_ID, t0.plusSeconds(90));

        verify(routingService, times(2)).getRoadRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble());
        assertThat(fallbackRes.routeFallback()).isTrue();
        assertThat(fallbackRes.remainingDistanceKm()).isEqualTo(412.0);
        assertThat(fallbackRes.eta()).isNotNull();
    }
}
