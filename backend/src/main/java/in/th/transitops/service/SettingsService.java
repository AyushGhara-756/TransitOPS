package in.th.transitops.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import in.th.transitops.dto.RbacMatrixRow;
import in.th.transitops.dto.SettingsRequest;
import in.th.transitops.dto.SettingsResponse;
import in.th.transitops.entity.AppSettings;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.repos.AppSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SettingsService {

    private final AppSettingsRepository appSettingsRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public SettingsResponse getSettings() {
        return SettingsResponse.fromEntity(loadSettings());
    }

    @Transactional
    public SettingsResponse updateSettings(SettingsRequest request) {
        AppSettings settings = loadSettings();
        if (request.depotName() != null && !request.depotName().isBlank()) {
            settings.setDepotName(request.depotName());
        }
        if (request.currency() != null && !request.currency().isBlank()) {
            settings.setCurrency(request.currency());
        }
        if (request.distanceUnit() != null && !request.distanceUnit().isBlank()) {
            settings.setDistanceUnit(request.distanceUnit());
        }
        return SettingsResponse.fromEntity(appSettingsRepository.save(settings));
    }

    @Transactional
    public List<RbacMatrixRow> getRbacMatrix() {
        AppSettings settings = loadSettings();
        if (settings.getRbacMatrix() == null || settings.getRbacMatrix().isBlank()) {
            return defaultMatrix();
        }
        try {
            return objectMapper.readValue(settings.getRbacMatrix(), new TypeReference<List<RbacMatrixRow>>() {
            });
        } catch (Exception ex) {
            return defaultMatrix();
        }
    }

    @Transactional
    public List<RbacMatrixRow> updateRbacMatrix(List<RbacMatrixRow> matrix) {
        if (matrix == null || matrix.isEmpty()) {
            throw new BadRequestException("RBAC matrix cannot be empty");
        }
        AppSettings settings = loadSettings();
        try {
            settings.setRbacMatrix(objectMapper.writeValueAsString(matrix));
        } catch (Exception ex) {
            throw new BadRequestException("RBAC matrix could not be serialized");
        }
        appSettingsRepository.save(settings);
        return matrix;
    }

    private AppSettings loadSettings() {
        return appSettingsRepository.findById(AppSettings.SINGLETON_ID)
                .orElseGet(() -> appSettingsRepository.save(new AppSettings()));
    }

    private List<RbacMatrixRow> defaultMatrix() {
        return List.of(
                new RbacMatrixRow("FLEET_MANAGER", "full", "full", "full", "view", "view"),
                new RbacMatrixRow("DISPATCHER", "view", "view", "full", "view", "none"),
                new RbacMatrixRow("SAFETY_OFFICER", "none", "full", "view", "none", "none"),
                new RbacMatrixRow("FINANCIAL_ANALYST", "view", "view", "view", "full", "full")
        );
    }
}
