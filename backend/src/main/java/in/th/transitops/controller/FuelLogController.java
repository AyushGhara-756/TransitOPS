package in.th.transitops.controller;

import in.th.transitops.dto.FuelLogRequest;
import in.th.transitops.dto.FuelLogResponse;
import in.th.transitops.service.FuelLogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/fuel-logs")
@RequiredArgsConstructor
class FuelLogController {

    private final FuelLogService fuelLogService;

    @GetMapping
    public ResponseEntity<List<FuelLogResponse>> findAll(
            @RequestParam(required = false) String search,
            @RequestParam(name = "sort_by", required = false) String sortBy,
            @RequestParam(name = "sort_order", required = false) String sortOrder
    ) {
        return ResponseEntity.ok(fuelLogService.findAll(search, sortBy, sortOrder));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FuelLogResponse> get(@PathVariable long id) {
        return ResponseEntity.ok(fuelLogService.get(id));
    }

    @PostMapping
    public ResponseEntity<FuelLogResponse> create(@Valid @RequestBody FuelLogRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fuelLogService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FuelLogResponse> update(
            @PathVariable long id,
            @Valid @RequestBody FuelLogRequest request
    ) {
        return ResponseEntity.ok(fuelLogService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        fuelLogService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
