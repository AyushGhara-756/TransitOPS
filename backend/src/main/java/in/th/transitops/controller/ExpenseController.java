package in.th.transitops.controller;

import in.th.transitops.dto.ExpenseRequest;
import in.th.transitops.dto.ExpenseResponse;
import in.th.transitops.dto.ExpenseSummaryResponse;
import in.th.transitops.service.ExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/expenses")
@RequiredArgsConstructor
class ExpenseController {

    private final ExpenseService expenseService;

    @GetMapping
    public ResponseEntity<List<ExpenseResponse>> findAll(
            @RequestParam(required = false) String search,
            @RequestParam(name = "sort_by", required = false) String sortBy,
            @RequestParam(name = "sort_order", required = false) String sortOrder
    ) {
        return ResponseEntity.ok(expenseService.findAll(search, sortBy, sortOrder));
    }

    @GetMapping("/summary")
    public ResponseEntity<ExpenseSummaryResponse> summary(
            @RequestParam(required = false) Long vehicleId
    ) {
        return ResponseEntity.ok(expenseService.summary(vehicleId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExpenseResponse> get(@PathVariable long id) {
        return ResponseEntity.ok(expenseService.get(id));
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> create(@Valid @RequestBody ExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(expenseService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ExpenseResponse> update(
            @PathVariable long id,
            @Valid @RequestBody ExpenseRequest request
    ) {
        return ResponseEntity.ok(expenseService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        expenseService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
