package in.th.transitops;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import in.th.transitops.repos.VehicleRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MongoTestCleanup mongoTestCleanup;

    @BeforeEach
    void resetDatabase() {
        mongoTestCleanup.resetAndSeed();
    }

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private in.th.transitops.repos.VehicleDocumentRepository vehicleDocumentRepository;

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/vehicles"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginReturnsUserBodyAndTokenHeaders() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@transitops.local","password":"Admin@123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().exists("Access_Token"))
                .andExpect(header().exists("Refresh_Token"))
                .andExpect(jsonPath("$.email").value("admin@transitops.local"))
                .andExpect(jsonPath("$.role").value("FLEET_MANAGER"))
                .andReturn();

        String token = result.getResponse().getHeader("Access_Token");
        assertThat(token).isNotBlank();

        mockMvc.perform(get("/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void registrationForcesDispatcherRoleAndCannotCreateVehicles() throws Exception {
        String email = "security-" + UUID.randomUUID() + "@example.com";
        MvcResult registration = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Security Test","email":"%s","password":"Password@123","companyCode":"TOPS-DEMO","role":"FLEET_MANAGER"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Access_Token"))
                .andExpect(jsonPath("$.role").value("DISPATCHER"))
                .andReturn();

        String dispatcherToken = registration.getResponse().getHeader("Access_Token");
        mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + dispatcherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model":"Denied Truck","type":"LCV","maxLoad":1000,"odometer":0,
                                 "acquisitionCost":1000000,"status":"AVAILABLE","region":"Test",
                                 "regId":"GJ-01-AA-0001"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void fleetManagerCanCreateVehicles() throws Exception {
        MvcResult login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@transitops.local","password":"Admin@123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String token = login.getResponse().getHeader("Access_Token");
        mockMvc.perform(post("/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model":"Allowed Truck","type":"LCV","maxLoad":1000,"odometer":0,
                                 "acquisitionCost":1000000,"status":"AVAILABLE","region":"Test",
                                 "regId":"GJ-01-AA-0002"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regId").value("GJ-01-AA-0002"));
    }

    @Test
    void openApiDocsAreAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
    }

    @Test
    void vehicleDocumentsCanBeUploadedListedAndDeleted() throws Exception {
        MvcResult login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@transitops.local","password":"Admin@123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = login.getResponse().getHeader("Access_Token");
        long vehicleId = vehicleRepository.findAll().get(0).getId();

        MockMultipartFile file = new MockMultipartFile(
                "file", "permit.pdf", "application/pdf", "test document".getBytes());

        mockMvc.perform(multipart("/vehicles/{id}/documents", vehicleId)
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("permit.pdf"))
                .andExpect(jsonPath("$.vehicleId").value(vehicleId));

        mockMvc.perform(get("/vehicles/{id}/documents", vehicleId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fileName").value("permit.pdf"));

        long documentId = vehicleDocumentRepository.findAll().get(0).getId();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/vehicles/documents/{id}", documentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void logoutRevokesBothAccessAndRefreshTokens() throws Exception {
        MvcResult login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@transitops.local","password":"Admin@123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String accessToken = login.getResponse().getHeader("Access_Token");
        String refreshToken = login.getResponse().getHeader("Refresh_Token");

        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .header("Refresh_Token", refreshToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isUnauthorized());
    }
}
