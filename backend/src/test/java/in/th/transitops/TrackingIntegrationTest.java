package in.th.transitops;

import in.th.transitops.dto.LocationUpdateRequest;
import in.th.transitops.dto.TrackingSnapshotResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Type;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class TrackingIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MongoTestCleanup mongoTestCleanup;

    @BeforeEach
    void resetDatabase() {
        mongoTestCleanup.resetAndSeed();
    }

    @Test
    void trackingEndpointsEnforceCompanyIsolationAndBroadcastStompUpdates() throws Exception {
        String emailA = "track-a-" + UUID.randomUUID() + "@alpha.test";
        String emailB = "track-b-" + UUID.randomUUID() + "@beta.test";

        MvcResult regA = mockMvc.perform(post("/auth/register-company")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyName":"Alpha Logistics","name":"Alice","email":"%s","password":"Password@123"}
                                """.formatted(emailA)))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenA = regA.getResponse().getHeader("Access_Token");

        MvcResult regB = mockMvc.perform(post("/auth/register-company")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyName":"Beta Logistics","name":"Bob","email":"%s","password":"Password@123"}
                                """.formatted(emailB)))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenB = regB.getResponse().getHeader("Access_Token");

        MvcResult vehicleRes = mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"regId":"KA-09-TR-1001","model":"Tata Prima","type":"HCV","maxLoad":15000,"odometer":1000,"acquisitionCost":2500000,"region":"South"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long vehicleId = objectMapper.readTree(vehicleRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult driverRes = mockMvc.perform(post("/drivers")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Kiran","contact":9111111111,"safetyScore":95,"licenseNo":"KA0920250000001","category":"HMV","expiry":"2029-12-31"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long driverId = objectMapper.readTree(driverRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult tripRes = mockMvc.perform(post("/trips")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"Bengaluru","destination":"Chennai","vehicleId":%d,"driverId":%d,"weight":4000,"plannedDistance":350}
                                """.formatted(vehicleId, driverId)))
                .andExpect(status().isCreated())
                .andReturn();
        long tripId = objectMapper.readTree(tripRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/trips/{id}/dispatch", tripId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // Connect authorized STOMP client for Company A
        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter());

        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + tokenA);
        StompSession session = stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                connectHeaders,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);

        BlockingQueue<TrackingSnapshotResponse> received = new LinkedBlockingDeque<>();
        session.subscribe("/topic/tracking/" + vehicleId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return TrackingSnapshotResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((TrackingSnapshotResponse) payload);
            }
        });

        // Give broker brief moment to register subscription
        Thread.sleep(200);

        Instant gpsTime = Instant.now().minusSeconds(10);
        LocationUpdateRequest update = new LocationUpdateRequest(
                vehicleId, 12.9780, 77.6200, 62.0, gpsTime, 95.0, true);

        mockMvc.perform(post("/tracking/locations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleId").value(vehicleId))
                .andExpect(jsonPath("$.trackingStatus").value("MOVING"));

        TrackingSnapshotResponse broadcast = received.poll(5, TimeUnit.SECONDS);
        assertThat(broadcast).isNotNull();
        assertThat(broadcast.vehicleId()).isEqualTo(vehicleId);
        assertThat(broadcast.latitude()).isEqualTo(12.9780);

        // Verify Company A can read snapshot and history
        mockMvc.perform(get("/tracking/vehicles/{id}", vehicleId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(tripId));

        MvcResult historyRes = mockMvc.perform(get("/tracking/trips/{id}/history", tripId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode historyNodes = objectMapper.readTree(historyRes.getResponse().getContentAsString());
        assertThat(historyNodes.size()).isEqualTo(1);

        // Verify Company B cannot read or post updates to Company A's vehicle
        mockMvc.perform(get("/tracking/vehicles/{id}", vehicleId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/tracking/locations")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isNotFound());

        session.disconnect();
        stompClient.stop();
    }
}
