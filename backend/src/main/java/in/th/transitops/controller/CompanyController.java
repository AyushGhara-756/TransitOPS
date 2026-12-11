package in.th.transitops.controller;

import in.th.transitops.dto.CompanyResponse;
import in.th.transitops.dto.CompanyUpdateRequest;
import in.th.transitops.dto.CompanyUserRequest;
import in.th.transitops.dto.UpdateUserRoleRequest;
import in.th.transitops.dto.UsersDto;
import in.th.transitops.service.CompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/company")
@RequiredArgsConstructor
class CompanyController {

    private final CompanyService companyService;

    @GetMapping
    public ResponseEntity<CompanyResponse> getCompany() {
        return ResponseEntity.ok(companyService.getCurrentCompany());
    }

    @PatchMapping
    public ResponseEntity<CompanyResponse> updateCompany(@Valid @RequestBody CompanyUpdateRequest request) {
        return ResponseEntity.ok(companyService.updateCurrentCompany(request));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UsersDto>> listUsers() {
        return ResponseEntity.ok(companyService.listUsers());
    }

    @PostMapping("/users")
    public ResponseEntity<UsersDto> createUser(@Valid @RequestBody CompanyUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(companyService.createUser(request));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<UsersDto> updateUserRole(
            @PathVariable long id,
            @Valid @RequestBody UpdateUserRoleRequest request
    ) {
        return ResponseEntity.ok(companyService.updateUserRole(id, request));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable long id) {
        companyService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
