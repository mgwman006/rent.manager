package tz.tante.rent.manager.controllers;

import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.responses.RentAppSummaryDTO;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.repositories.TenantRepository;

@RestController
@RequestMapping("/v1/summary")
@AllArgsConstructor
public class SummaryController
{
  private final RentalProfileRepository rentalProfileRepository;
  private final TenantRepository tenantRepository;

  @GetMapping
  public ResponseEntity<ApiResponse<RentAppSummaryDTO>> getSummary()
  {
    return ResponseEntity.ok(ApiResponse.success(
      new RentAppSummaryDTO(rentalProfileRepository.count(), tenantRepository.count()),
      200
    ));
  }
}
