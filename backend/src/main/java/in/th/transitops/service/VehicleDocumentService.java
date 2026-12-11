package in.th.transitops.service;

import in.th.transitops.dto.VehicleDocumentResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.entity.VehicleDocument;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.VehicleDocumentRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VehicleDocumentService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");

    private final VehicleDocumentRepository documentRepository;
    private final VehicleRepository vehicleRepository;
    private final TenantContext tenantContext;

    public VehicleDocumentResponse upload(long vehicleId, MultipartFile file) {
        Company company = tenantContext.currentCompany();
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(vehicleId, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", vehicleId));
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("A document file is required");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("Document must be 5 MB or smaller");
        }

        String fileName = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String contentType = file.getContentType();
        if (!isAllowed(contentType, fileName)) {
            throw new BadRequestException("Only PDF, JPG, and PNG documents are supported");
        }

        VehicleDocument document = new VehicleDocument();
        document.setCompany(company);
        document.setVehicle(vehicle);
        document.setFileName(fileName);
        document.setContentType(contentType == null ? "application/octet-stream" : contentType);
        document.setFileSize(file.getSize());
        document.setUploadedAt(Instant.now());
        try {
            document.setContent(file.getBytes());
        } catch (IOException ex) {
            throw new BadRequestException("The document could not be read");
        }
        return VehicleDocumentResponse.fromEntity(documentRepository.save(document));
    }

    public List<VehicleDocumentResponse> list(long vehicleId) {
        long companyId = tenantContext.currentCompanyId();
        if (!vehicleRepository.existsByIdAndCompanyId(vehicleId, companyId)) {
            throw new ResourceNotFoundException("Vehicle", vehicleId);
        }
        return documentRepository.findByCompanyIdAndVehicleIdOrderByUploadedAtDesc(companyId, vehicleId).stream()
                .map(VehicleDocumentResponse::fromEntity)
                .toList();
    }

    public void delete(long documentId) {
        documentRepository.delete(find(documentId));
    }

    public Download download(long documentId) {
        VehicleDocument document = find(documentId);
        return new Download(document.getFileName(), document.getContentType(), document.getContent());
    }

    private VehicleDocument find(long documentId) {
        return documentRepository.findByIdAndCompanyId(documentId, tenantContext.currentCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle document", documentId));
    }

    private boolean isAllowed(String contentType, String fileName) {
        if (contentType != null && ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            return true;
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return false;
        }
        String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ALLOWED_EXTENSIONS.contains(extension);
    }

    public record Download(String fileName, String contentType, byte[] content) {
    }
}
