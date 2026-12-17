package tz.tante.rent.manager.support.controllers;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.support.models.dtos.requests.SupportRequestCreateDTO;
import tz.tante.rent.manager.support.models.dtos.responses.SupportRequestDetailsDTO;
import tz.tante.rent.manager.support.services.SupportRequestService;

import java.util.List;

@RestController
@RequestMapping("/v1/support")
@AllArgsConstructor
public class SupportController
{
  private final SupportRequestService service;

  @PostMapping
  public ResponseEntity<ApiResponse<SupportRequestDetailsDTO>> create(
    @Valid @RequestBody SupportRequestCreateDTO request
  )
  {
    return ResponseEntity.status(HttpStatus.CREATED)
      .body(ApiResponse.success(service.create(request), HttpStatus.CREATED.value()));
  }

  @GetMapping
  public ResponseEntity<ApiResponse<List<SupportRequestDetailsDTO>>> getAll()
  {
    return ResponseEntity.ok(ApiResponse.success(service.getAll(), HttpStatus.OK.value()));
  }
}
