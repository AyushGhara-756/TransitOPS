package in.th.transitops.controller;

import in.th.transitops.dto.CompleteTripRequest;
import in.th.transitops.dto.TripRequest;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.service.TripService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/trips")
@RequiredArgsConstructor
class TripController {

    private final TripService tripService;

    @GetMapping
    public ResponseEntity<PagedModel<TripResponse>> findAll(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @PageableDefault(page = 0, size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable page
    ) {
        return ResponseEntity.ok(tripService.findAll(search, status, page));
    }

    @GetMapping("/live")
    public ResponseEntity<List<TripResponse>> liveTrips() {
        return ResponseEntity.ok(tripService.getLive());
    }

    @GetMapping("/recent")
    public ResponseEntity<List<TripResponse>> recentTrips(
            @RequestParam(defaultValue = "5") int limit
    ) {
        return ResponseEntity.ok(tripService.recent(limit));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TripResponse> getTrip(@PathVariable long id) {
        return ResponseEntity.ok(tripService.getById(id));
    }

    @PostMapping
    public ResponseEntity<TripResponse> createTrip(@Valid @RequestBody TripRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tripService.create(request));
    }

    @PostMapping("/bulk-trip")
    public ResponseEntity<Boolean> addTripCsv(@RequestPart MultipartFile file) {
        tripService.createFromCsv(file);
        return ResponseEntity.ok(true);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TripResponse> updateTrip(
            @PathVariable long id,
            @Valid @RequestBody TripRequest request
    ) {
        return ResponseEntity.ok(tripService.update(id, request));
    }

    @PostMapping("/{id}/dispatch")
    public ResponseEntity<TripResponse> dispatch(@PathVariable long id) {
        return ResponseEntity.ok(tripService.dispatch(id));
    }

    @RequestMapping(value = "/{id}/complete", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public ResponseEntity<TripResponse> complete(
            @PathVariable long id,
            @Valid @RequestBody(required = false) CompleteTripRequest request
    ) {
        return ResponseEntity.ok(tripService.complete(id, request));
    }

    @RequestMapping(value = "/{id}/cancel", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public ResponseEntity<TripResponse> cancel(@PathVariable long id) {
        return ResponseEntity.ok(tripService.cancel(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTrip(@PathVariable long id) {
        tripService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
