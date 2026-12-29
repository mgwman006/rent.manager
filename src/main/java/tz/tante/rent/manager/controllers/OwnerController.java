package tz.tante.rent.manager.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.owners.CreateOwnerDTO;
import tz.tante.rent.manager.models.dtos.responses.owners.OwnerDetailsDTO;
import tz.tante.rent.manager.services.OwnerService;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("v1/owners")
public class OwnerController
{
  private final OwnerService ownerService;

  @PostMapping
  public ResponseEntity<ApiResponse<OwnerDetailsDTO>> create(@Valid @RequestBody CreateOwnerDTO request)
  {
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(ownerService.create(request), HttpStatus.CREATED.value()));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ApiResponse<OwnerDetailsDTO>> get(@PathVariable Long id)
  {
    return ResponseEntity.ok(ApiResponse.success(ownerService.get(id), HttpStatus.OK.value()));
  }

  @GetMapping("/{userAccountId}/{organizationId}")
  public ResponseEntity<ApiResponse<List<OwnerDetailsDTO>>> getAllOwnersByUserAccountIdOrOrganizationId(@PathVariable(required = false) Long userAccountId, @PathVariable(required = false) Long organizationId)
  {
    List<OwnerDetailsDTO> ownerDetailsDTOs = ownerService.getAllOwnersByUserAccountIdOrOrganizationId(userAccountId, organizationId);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(ownerDetailsDTOs, HttpStatus.OK.value()));
  }
}
