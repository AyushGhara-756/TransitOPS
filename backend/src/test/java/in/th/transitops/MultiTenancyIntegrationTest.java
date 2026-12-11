package in.th.transitops;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class MultiTenancyIntegrationTest {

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
    void companiesAreFullyIsolatedAndManageIndependentDataAndUsers() throws Exception {
        String emailA = "alpha-" + UUID.randomUUID() + "@alpha.test";
        String emailB = "beta-" + UUID.randomUUID() + "@beta.test";

        MvcResult regA = mockMvc.perform(post("/auth/register-company")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyName":"Company Alpha","name":"Alice Admin","email":"%s","password":"Password@123"}
                                """.formatted(emailA)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Access_Token"))
                .andExpect(jsonPath("$.role").value("FLEET_MANAGER"))
                .andExpect(jsonPath("$.companyName").value("Company Alpha"))
                .andReturn();

        MvcResult regB = mockMvc.perform(post("/auth/register-company")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyName":"Company Beta","name":"Bob Admin","email":"%s","password":"Password@123"}
                                """.formatted(emailB)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Access_Token"))
                .andExpect(jsonPath("$.role").value("FLEET_MANAGER"))
                .andExpect(jsonPath("$.companyName").value("Company Beta"))
                .andReturn();

        JsonNode userA = objectMapper.readTree(regA.getResponse().getContentAsString());
        JsonNode userB = objectMapper.readTree(regB.getResponse().getContentAsString());
        assertThat(userA.get("companyId").asLong()).isNotEqualTo(userB.get("companyId").asLong());
        assertThat(userA.get("companyCode").asText()).isNotEqualTo(userB.get("companyCode").asText());

        String tokenA = regA.getResponse().getHeader("Access_Token");
        String tokenB = regB.getResponse().getHeader("Access_Token");

        // Company A creates vehicle and driver
        MvcResult vehicleARes = mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model":"Alpha Van","type":"LCV","maxLoad":1200,"odometer":1000,
                                 "acquisitionCost":1500000,"region":"North","regId":"KA-99-XX-0001"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long vehicleAId = objectMapper.readTree(vehicleARes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult driverARes = mockMvc.perform(post("/drivers")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alpha Driver","contact":9876543210,"safetyScore":95,
                                 "licenseNo":"KA9920251234567","category":"LMV","expiry":"2030-01-01"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long driverAId = objectMapper.readTree(driverARes.getResponse().getContentAsString()).get("id").asLong();

        // Same regId and licenseNo in Company A is rejected with 409 Conflict
        mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model":"Duplicate","type":"LCV","maxLoad":1200,"odometer":1000,
                                 "acquisitionCost":1500000,"region":"North","regId":"KA-99-XX-0001"}
                                """))
                .andExpect(status().isConflict());

        // Same regId and licenseNo in Company B succeeds independently
        mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model":"Beta Van","type":"LCV","maxLoad":1200,"odometer":500,
                                 "acquisitionCost":1400000,"region":"East","regId":"KA-99-XX-0001"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/drivers")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Beta Driver","contact":9123456780,"safetyScore":90,
                                 "licenseNo":"KA9920251234567","category":"LMV","expiry":"2030-01-01"}
                                """))
                .andExpect(status().isCreated());

        // Cross-tenant isolation: Company B cannot see or access Company A's vehicle, driver, or search results
        mockMvc.perform(get("/vehicles/{id}", vehicleAId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/drivers/{id}", driverAId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/search").param("q", "Alpha").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicles").isEmpty())
                .andExpect(jsonPath("$.drivers").isEmpty());

        // Settings isolation
        mockMvc.perform(patch("/settings")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"depotName":"Alpha North Hub","currency":"USD","distanceUnit":"mi"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/settings").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depotName").value("Company Beta Central Depot"))
                .andExpect(jsonPath("$.currency").value("INR"));

        // Company A Admin creates a Dispatcher user with RBAC
        String dispatcherEmail = "disp-" + UUID.randomUUID() + "@alpha.test";
        MvcResult createdUser = mockMvc.perform(post("/company/users")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alpha Dispatcher","email":"%s","password":"Password@123","role":"DISPATCHER"}
                                """.formatted(dispatcherEmail)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DISPATCHER"))
                .andExpect(jsonPath("$.companyName").value("Company Alpha"))
                .andReturn();
        long dispatcherId = objectMapper.readTree(createdUser.getResponse().getContentAsString()).get("id").asLong();

        // Company B Admin cannot see or delete Company A's dispatcher
        mockMvc.perform(get("/company/users").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(delete("/company/users/{id}", dispatcherId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Company A Dispatcher logs in, sees Company A's vehicle, and cannot create vehicles (RBAC)
        MvcResult dispatcherLogin = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Password@123"}
                                """.formatted(dispatcherEmail)))
                .andExpect(status().isOk())
                .andReturn();
        String dispatcherToken = dispatcherLogin.getResponse().getHeader("Access_Token");

        mockMvc.perform(get("/vehicles").header("Authorization", "Bearer " + dispatcherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].model").value("Alpha Van"));

        mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + dispatcherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model":"Denied","type":"LCV","maxLoad":500,"odometer":0,
                                 "acquisitionCost":1000000,"region":"North","regId":"KA-99-XX-0002"}
                                """))
                .andExpect(status().isForbidden());
    }
}
