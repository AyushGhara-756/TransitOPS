package in.th.transitops.controller;

import in.th.transitops.exception.BadRequestException;
import in.th.transitops.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
class ReportController {

    private final ReportService reportService;

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "csv") String format) {
        if (!"csv".equalsIgnoreCase(format == null ? "" : format.trim())) {
            throw new BadRequestException("Only CSV export is supported. Use format=csv");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"transitops-report.csv\"")
                .body(reportService.exportCsv());
    }
}
