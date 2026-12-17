package support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tz.tante.rent.manager.support.models.dtos.requests.SupportRequestCreateDTO;
import tz.tante.rent.manager.support.models.dtos.responses.SupportRequestDetailsDTO;
import tz.tante.rent.manager.support.models.entities.SupportRequest;
import tz.tante.rent.manager.support.models.enums.SupportRequestStatus;
import tz.tante.rent.manager.support.repositories.SupportRequestRepository;
import tz.tante.rent.manager.support.services.SupportRequestService;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportRequestServiceTest
{
  @Mock
  private SupportRequestRepository repository;

  private SupportRequestService service;

  @BeforeEach
  void setUp()
  {
    service = new SupportRequestService(repository);
  }

  @Test
  void createTrimsInputAndGeneratesOpenReference()
  {
    SupportRequestCreateDTO request = new SupportRequestCreateDTO(
      "  Jane Doe ",
      "  jane@example.com ",
      "  +255700000000 ",
      "  Need help ",
      "  Please assist "
    );
    when(repository.save(any(SupportRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

    SupportRequestDetailsDTO result = service.create(request);

    assertTrue(result.reference().matches("SUP-[A-F0-9]{8}"));
    assertEquals("Jane Doe", result.name());
    assertEquals("jane@example.com", result.email());
    assertEquals("+255700000000", result.phoneNumber());
    assertEquals("Need help", result.subject());
    assertEquals("Please assist", result.message());
    assertEquals(SupportRequestStatus.OPEN, result.status());
    verify(repository).save(any(SupportRequest.class));
  }

  @Test
  void createAllowsMissingEmail()
  {
    SupportRequestCreateDTO request = new SupportRequestCreateDTO(
      "Jane Doe",
      null,
      "+255700000000",
      "Need help",
      "Please assist"
    );
    when(repository.save(any(SupportRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

    SupportRequestDetailsDTO result = service.create(request);

    assertNull(result.email());
    assertEquals("+255700000000", result.phoneNumber());
  }

  @Test
  void getAllMapsRequestsInRepositoryOrder()
  {
    SupportRequest request = new SupportRequest();
    request.setId(1L);
    request.setReference("SUP-12345678");
    request.setName("Jane Doe");
    request.setEmail("jane@example.com");
    request.setSubject("Need help");
    request.setMessage("Please assist");
    request.setStatus(SupportRequestStatus.OPEN);
    request.setCreatedAt(LocalDateTime.of(2026, 12, 17, 12, 0));
    when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(request));

    List<SupportRequestDetailsDTO> result = service.getAll();

    assertEquals(1, result.size());
    assertEquals("SUP-12345678", result.getFirst().reference());
    assertEquals(request.getCreatedAt(), result.getFirst().createdAt());
  }
}
