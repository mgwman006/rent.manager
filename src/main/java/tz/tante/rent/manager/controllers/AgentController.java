package tz.tante.rent.manager.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.agents.CreateAgentDTO;
import tz.tante.rent.manager.models.dtos.responses.agents.AgentDetailsDTO;
import tz.tante.rent.manager.services.AgentService;

@RestController
@RequiredArgsConstructor
@RequestMapping("v1/agents")
public class AgentController
{
  private final AgentService agentService;

  @PostMapping
  public ResponseEntity<ApiResponse<AgentDetailsDTO>> create(@Valid @RequestBody CreateAgentDTO request)
  {
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(agentService.create(request), HttpStatus.CREATED.value()));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ApiResponse<AgentDetailsDTO>> get(@PathVariable Long id)
  {
    return ResponseEntity.ok(ApiResponse.success(agentService.get(id), HttpStatus.OK.value()));
  }
}
