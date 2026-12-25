package tz.tante.rent.manager.controllers;


import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.CreateRentalProfileDTO;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.UpdateRentalProfileTypeDTO;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.UpdateViewingServiceFeeDTO;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileVirtualAccountDetailsDTO;
import tz.tante.rent.manager.services.RentalProfileService;

import java.util.List;

@RestController
@AllArgsConstructor
@Setter
@Getter
@RequestMapping("v1/rentalprofiles")
public class RentalProfileController
{
  private final RentalProfileService rentalProfileService;

  @PostMapping
  public ResponseEntity<ApiResponse<RentalProfileDetailsDTO>> createRentalProfile(@Valid @RequestBody CreateRentalProfileDTO request)
  {
    RentalProfileDetailsDTO rentalProfileDetailsDTO = rentalProfileService.createRentalProfile(request);
    return ResponseEntity.status(HttpStatus.CREATED)
      .body(ApiResponse.success(rentalProfileDetailsDTO, HttpStatus.CREATED.value()));
  }

  @PatchMapping("/{rentalProfileId}/type")
  public ResponseEntity<ApiResponse<RentalProfileDetailsDTO>> changeRentalProfileType(
    @PathVariable Long rentalProfileId,
    @Valid @RequestBody UpdateRentalProfileTypeDTO request
  )
  {
    RentalProfileDetailsDTO rentalProfileDetailsDTO = rentalProfileService.changeRentalProfileType(rentalProfileId, request);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(rentalProfileDetailsDTO, HttpStatus.OK.value()));
  }

  @GetMapping("/{rentalProfileId}")
  public ResponseEntity<ApiResponse<RentalProfileDetailsDTO>> getRentalProfile(@PathVariable Long rentalProfileId)
  {
    RentalProfileDetailsDTO rentalProfileDetailsDTO = rentalProfileService.getRentalProfile(rentalProfileId);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(rentalProfileDetailsDTO, HttpStatus.OK.value()));
  }

  @PatchMapping("/{rentalProfileId}/viewing-service-fee")
  public ResponseEntity<ApiResponse<RentalProfileDetailsDTO>> updateViewingServiceFee(
    @PathVariable Long rentalProfileId, @Valid @RequestBody UpdateViewingServiceFeeDTO request)
  {
    return ResponseEntity.ok(ApiResponse.success(
      rentalProfileService.updateViewingServiceFee(rentalProfileId, request), HttpStatus.OK.value()));
  }

  @PostMapping("/{rentalProfileId}/virtual-account")
  public ResponseEntity<ApiResponse<RentalProfileVirtualAccountDetailsDTO>> createVirtualAccount(@PathVariable Long rentalProfileId)
  {
    return ResponseEntity.ok(ApiResponse.success(
      rentalProfileService.createVirtualAccount(rentalProfileId), HttpStatus.OK.value()));
  }

  @GetMapping("/{userId}/{organizationId}")
  public ResponseEntity<ApiResponse<List<RentalProfileDetailsDTO>>> getAllRentalProfilesByUserIdOrOrganizationId(@PathVariable(required = false) Long userId, @PathVariable(required = false) Long organizationId)
  {
    List<RentalProfileDetailsDTO> rentalProfileDetailsDTOs = rentalProfileService.getAllRentalProfilesByUserIdOrOrganizationId(userId, organizationId);
    return ResponseEntity.status(HttpStatus.OK)
      .body(ApiResponse.success(rentalProfileDetailsDTOs, HttpStatus.OK.value()));
  }
}
