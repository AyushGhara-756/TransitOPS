package in.th.transitops.controller;

import in.th.transitops.dto.VehicleDocumentResponse;
import in.th.transitops.service.VehicleDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/vehicles")
@RequiredArgsConstructor
class VehicleDocumentController {

    private final VehicleDocumentService documentService;

    @PostMapping(value = "/{vehicleId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VehicleDocumentResponse> upload(
            @PathVariable long vehicleId,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.upload(vehicleId, file));
    }

    @GetMapping("/{vehicleId}/documents")
    public ResponseEntity<List<VehicleDocumentResponse>> list(@PathVariable long vehicleId) {
        return ResponseEntity.ok(documentService.list(vehicleId));
    }

    @GetMapping("/documents/{documentId}/download")
    public ResponseEntity<byte[]> download(@PathVariable long documentId) {
        VehicleDocumentService.Download download = documentService.download(documentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(download.fileName()).build().toString())
                .contentType(MediaType.parseMediaType(download.contentType()))
                .body(download.content());
    }

    @DeleteMapping("/documents/{documentId}")
    public ResponseEntity<Void> delete(@PathVariable long documentId) {
        documentService.delete(documentId);
        return ResponseEntity.noContent().build();
    }
}
