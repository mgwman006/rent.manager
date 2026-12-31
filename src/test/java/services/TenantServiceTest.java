package services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import tz.tante.rent.manager.exceptions.ResourceExistException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.models.dtos.requests.Tenants.CreateTenantDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.UpdateTenantDTO;
import tz.tante.rent.manager.models.dtos.responses.TenantDetailsDTO;
import tz.tante.rent.manager.models.entities.Tenant;
import tz.tante.rent.manager.repositories.TenantRepository;
import tz.tante.rent.manager.services.TenantService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TenantServiceTest
{
  @Mock
  private TenantRepository tenantRepository;

  private TenantService tenantService;

  @BeforeEach
  public void setUp()
  {
    tenantService = new TenantService(tenantRepository);
  }

  @Test
  public void createTenant_savesNormalizedTenant()
  {
    CreateTenantDTO request = new CreateTenantDTO(7L, " Asha ", " Mushi ", "0712 345 678", " ");
    when(tenantRepository.findByUserAccountId(7L)).thenReturn(Optional.empty());
    when(tenantRepository.findByPhoneNumber("+255712345678")).thenReturn(Optional.empty());
    when(tenantRepository.saveAndFlush(any(Tenant.class))).thenAnswer(invocation -> {
      Tenant saved = invocation.getArgument(0);
      saved.setId(21L);
      return saved;
    });

    TenantDetailsDTO result = tenantService.createTenant(request);

    ArgumentCaptor<Tenant> captor = ArgumentCaptor.forClass(Tenant.class);
    verify(tenantRepository).saveAndFlush(captor.capture());
    assertEquals("Asha", captor.getValue().getFirstName());
    assertEquals("Mushi", captor.getValue().getLastName());
    assertEquals("+255712345678", captor.getValue().getPhoneNumber());
    assertNull(captor.getValue().getEmail());
    assertEquals(21L, result.id());
    assertEquals(7L, result.userId());
  }

  @Test
  public void createTenant_whenUserAlreadyHasTenant_throwsWithoutSaving()
  {
    when(tenantRepository.findByUserAccountId(7L)).thenReturn(Optional.of(new Tenant()));

    assertThrows(ResourceExistException.class,
      () -> tenantService.createTenant(new CreateTenantDTO(7L, "Asha", "Mushi", "0712345678", null)));
    verify(tenantRepository, never()).saveAndFlush(any());
  }

  @Test
  public void createTenant_whenPhoneAlreadyUsed_throwsWithoutSaving()
  {
    when(tenantRepository.findByUserAccountId(7L)).thenReturn(Optional.empty());
    when(tenantRepository.findByPhoneNumber("+255712345678")).thenReturn(Optional.of(new Tenant()));

    assertThrows(ResourceExistException.class,
      () -> tenantService.createTenant(new CreateTenantDTO(7L, "Asha", "Mushi", "0712345678", null)));
    verify(tenantRepository, never()).saveAndFlush(any());
  }

  @Test
  public void createTenant_whenConcurrentInsertConflicts_throwsResourceExist()
  {
    when(tenantRepository.findByUserAccountId(7L)).thenReturn(Optional.empty());
    when(tenantRepository.findByPhoneNumber("+255712345678")).thenReturn(Optional.empty());
    when(tenantRepository.saveAndFlush(any(Tenant.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

    assertThrows(ResourceExistException.class,
      () -> tenantService.createTenant(new CreateTenantDTO(7L, "Asha", "Mushi", "0712345678", null)));
  }

  @Test
  public void getTenantDetailsByUserAccountId_whenMissing_throwsNotFound()
  {
    when(tenantRepository.findByUserAccountId(9L)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> tenantService.getTenantDetailsByUserAccountId(9L));
  }

  private Tenant existingTenant()
  {
    Tenant tenant = new Tenant();
    tenant.setId(21L);
    tenant.setUserAccountId(7L);
    tenant.setFirstName("Asha");
    tenant.setLastName("Mushi");
    tenant.setEmail("asha@example.com");
    tenant.setPhoneNumber("+255712345678");
    return tenant;
  }

  @Test
  public void updateTenant_updatesOnlyProvidedField()
  {
    Tenant tenant = existingTenant();
    when(tenantRepository.findById(21L)).thenReturn(Optional.of(tenant));
    when(tenantRepository.save(tenant)).thenReturn(tenant);

    TenantDetailsDTO result = tenantService.updateTenant(21L, new UpdateTenantDTO(" Amina ", null, null));

    assertEquals("Amina", result.firstName());
    assertEquals("Mushi", result.lastName());
    assertEquals("asha@example.com", result.email());
    assertEquals("+255712345678", result.phoneNumber());
  }

  @Test
  public void updateTenant_emptyEmailClearsIt()
  {
    Tenant tenant = existingTenant();
    when(tenantRepository.findById(21L)).thenReturn(Optional.of(tenant));
    when(tenantRepository.save(tenant)).thenReturn(tenant);

    assertNull(tenantService.updateTenant(21L, new UpdateTenantDTO(null, null, "")).email());
  }

  @Test
  public void updateTenant_rejectsEmptyRequestAndBlankNames()
  {
    assertThrows(TanteException.class, () -> tenantService.updateTenant(21L, new UpdateTenantDTO(null, null, null)));
    assertThrows(TanteException.class, () -> tenantService.updateTenant(21L, new UpdateTenantDTO("  ", null, null)));
    assertThrows(TanteException.class, () -> tenantService.updateTenant(21L, new UpdateTenantDTO(null, "", null)));
    verify(tenantRepository, never()).save(any());
  }

  @Test
  public void updateTenant_whenMissing_throwsNotFound()
  {
    when(tenantRepository.findById(99L)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> tenantService.updateTenant(99L, new UpdateTenantDTO("Amina", null, null)));
  }
}
