package tz.tante.rent.manager.support.services;

import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.support.models.dtos.requests.SupportRequestCreateDTO;
import tz.tante.rent.manager.support.models.dtos.responses.SupportRequestDetailsDTO;
import tz.tante.rent.manager.support.models.entities.SupportRequest;
import tz.tante.rent.manager.support.repositories.SupportRequestRepository;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class SupportRequestService
{
  private final SupportRequestRepository repository;

  @Transactional
  public SupportRequestDetailsDTO create(SupportRequestCreateDTO request)
  {
    SupportRequest supportRequest = new SupportRequest();
    supportRequest.setReference("SUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    supportRequest.setName(request.name().trim());
    supportRequest.setEmail(request.email() == null || request.email().isBlank()
      ? null
      : request.email().trim());
    supportRequest.setPhoneNumber(request.phoneNumber().trim());
    supportRequest.setSubject(request.subject().trim());
    supportRequest.setMessage(request.message().trim());
    return toDetails(repository.save(supportRequest));
  }

  public List<SupportRequestDetailsDTO> getAll()
  {
    return repository.findAllByOrderByCreatedAtDesc().stream()
      .map(SupportRequestService::toDetails)
      .toList();
  }

  private static SupportRequestDetailsDTO toDetails(SupportRequest request)
  {
    return new SupportRequestDetailsDTO(
      request.getId(),
      request.getReference(),
      request.getName(),
      request.getEmail(),
      request.getPhoneNumber(),
      request.getSubject(),
      request.getMessage(),
      request.getStatus(),
      request.getCreatedAt(),
      request.getAssignedTo(),
      request.getClosedBy()
    );
  }
}
