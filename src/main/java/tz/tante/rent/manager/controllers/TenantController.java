package tz.tante.rent.manager.controllers;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.Tenants.CreateTenantDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.UpdateTenantDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.TenantEmailUpdateDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.TenantNamesUpdateDTO;
import tz.tante.rent.manager.models.dtos.responses.TenantDetailsDTO;
import tz.tante.rent.manager.services.TenantService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/tenants")
@Setter
@AllArgsConstructor
public class TenantController
{
  private final TenantService tenantService;

  @PostMapping
  public ResponseEntity<ApiResponse<TenantDetailsDTO>> createTenant(@Valid @RequestBody CreateTenantDTO request)
  {
    TenantDetailsDTO tenantDetails = tenantService.createTenant(request);
    return ResponseEntity.status(HttpStatus.CREATED)
      .body(ApiResponse.success(tenantDetails, HttpStatus.CREATED.value()));
  }

  @PatchMapping("/{id}")
  public ResponseEntity<ApiResponse<TenantDetailsDTO>> updateTenant(@PathVariable Long id, @Valid @RequestBody UpdateTenantDTO request)
  {
    TenantDetailsDTO tenantDetails = tenantService.updateTenant(id, request);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(tenantDetails, HttpStatus.OK.value()));
  }

  @GetMapping
  public ResponseEntity<ApiResponse<TenantDetailsDTO>> getTenantDetailsByUserAccountId(@RequestParam Long userAccountId)
  {
      TenantDetailsDTO tenantDetails = tenantService.getTenantDetailsByUserAccountId(userAccountId);
      return ResponseEntity.status(HttpStatus.OK).
        body(ApiResponse.success(tenantDetails, HttpStatus.OK.value()));
  }

  @PatchMapping("/{tenantId}/email")
  public ResponseEntity<ApiResponse<TenantDetailsDTO>> updateTenantEmail(
    @PathVariable Long tenantId, @Valid @RequestBody TenantEmailUpdateDTO request)
  {
    TenantDetailsDTO tenantDetails = tenantService.updateTenantEmail(tenantId, request);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(tenantDetails, HttpStatus.OK.value()));
  }

  @PatchMapping("/{tenantId}/names")
  public ResponseEntity<ApiResponse<TenantDetailsDTO>> updateTenantNames(
    @PathVariable Long tenantId, @Valid @RequestBody TenantNamesUpdateDTO request)
  {
    TenantDetailsDTO tenantDetails = tenantService.updateTenantNames(tenantId, request);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(tenantDetails, HttpStatus.OK.value()));
  }

}
