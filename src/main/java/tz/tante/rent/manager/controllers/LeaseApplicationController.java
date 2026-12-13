package tz.tante.rent.manager.controllers;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.LeaseApplicationCreateDTO;
import tz.tante.rent.manager.models.dtos.responses.LeaseApplicationDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.services.LeaseApplicationService;

import java.util.List;

@RestController
@RequestMapping("/v1/lease-applications")
@AllArgsConstructor
public class LeaseApplicationController
{
  private final LeaseApplicationService leaseApplicationService;

  @PostMapping
  public ResponseEntity<ApiResponse<LeaseApplicationDetailsDTO>> create(
    @Valid @RequestBody LeaseApplicationCreateDTO request
  )
  {
    return ResponseEntity.status(HttpStatus.CREATED)
      .body(ApiResponse.success(leaseApplicationService.create(request), HttpStatus.CREATED.value()));
  }

  @GetMapping("/rental-profile/{rentalProfileId}")
  public ResponseEntity<ApiResponse<List<LeaseApplicationDetailsDTO>>> getByRentalProfile(
    @PathVariable Long rentalProfileId
  )
  {
    return ResponseEntity.ok(ApiResponse.success(
      leaseApplicationService.getByRentalProfile(rentalProfileId),
      HttpStatus.OK.value()
    ));
  }

  @GetMapping("/requester/{requesterUserAccountId}")
  public ResponseEntity<ApiResponse<List<LeaseApplicationDetailsDTO>>> getByRequester(
    @PathVariable Long requesterUserAccountId
  )
  {
    return ResponseEntity.ok(ApiResponse.success(
      leaseApplicationService.getByRequester(requesterUserAccountId),
      HttpStatus.OK.value()
    ));
  }

  @PatchMapping("/{applicationId}/approve")
  public ResponseEntity<ApiResponse<LeaseApplicationDetailsDTO>> approve(@PathVariable Long applicationId)
  {
    return ResponseEntity.ok(ApiResponse.success(
      leaseApplicationService.approve(applicationId),
      HttpStatus.OK.value()
    ));
  }

  @PatchMapping("/{applicationId}/reject")
  public ResponseEntity<ApiResponse<LeaseApplicationDetailsDTO>> reject(@PathVariable Long applicationId)
  {
    return ResponseEntity.ok(ApiResponse.success(
      leaseApplicationService.reject(applicationId),
      HttpStatus.OK.value()
    ));
  }

  @PatchMapping("/{applicationId}/complete")
  public ResponseEntity<ApiResponse<LeaseApplicationDetailsDTO>> complete(@PathVariable Long applicationId)
  {
    return ResponseEntity.ok(ApiResponse.success(
      leaseApplicationService.complete(applicationId),
      HttpStatus.OK.value()
    ));
  }

  @PostMapping("/payment/callback")
  public ResponseEntity<ApiResponse<LeaseApplicationDetailsDTO>> paymentCallback(
    @RequestBody PaymentIntentDetailsDTO intent
  )
  {
    return ResponseEntity.ok(ApiResponse.success(
      leaseApplicationService.handlePaymentCallback(intent),
      HttpStatus.OK.value()
    ));
  }
}
