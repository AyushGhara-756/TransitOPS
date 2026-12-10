package in.th.transitops.dto;

import in.th.transitops.entity.VehicleDocument;

import java.time.Instant;

public record VehicleDocumentResponse(
        long id,
        long vehicleId,
        String fileName,
        String contentType,
        long fileSize,
        Instant uploadedAt
) {
    public static VehicleDocumentResponse fromEntity(VehicleDocument document) {
        return new VehicleDocumentResponse(
                document.getId(),
                document.getVehicle().getId(),
                document.getFileName(),
                document.getContentType(),
                document.getFileSize(),
                document.getUploadedAt()
        );
    }
}
