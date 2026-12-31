package tz.tante.rent.manager.services;

import lombok.AllArgsConstructor;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.exceptions.ResourceExistException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.models.dtos.requests.Tenants.CreateTenantDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.TenantContactUpdateDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.UpdateTenantDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.TenantEmailUpdateDTO;
import tz.tante.rent.manager.models.dtos.requests.Tenants.TenantNamesUpdateDTO;
import tz.tante.rent.manager.models.dtos.responses.TenantDetailsDTO;
import tz.tante.rent.manager.models.entities.Tenant;
import tz.tante.rent.manager.repositories.TenantRepository;
import tz.tante.rent.manager.utilities.Utils;

@Service
@Setter
@AllArgsConstructor
public class TenantService
{
  private final TenantRepository tenantRepository;

  public TenantDetailsDTO createTenant(CreateTenantDTO request)
  {

    if (tenantRepository.findByUserAccountId(request.userAccountId()).isPresent())
    {
      throw new ResourceExistException("Tenant profile for user with ID " + request.userAccountId() + " already exists.");
    }

    String phoneNumber = Utils.normalizePhone(request.phoneNumber());
    if (tenantRepository.findByPhoneNumber(phoneNumber).isPresent())
    {
      throw new ResourceExistException("A tenant profile with phone number " + phoneNumber + " already exists.");
    }

    Tenant tenant = new Tenant();
    tenant.setUserAccountId(request.userAccountId());
    tenant.setFirstName(request.firstName().trim());
    tenant.setLastName(request.lastName().trim());
    tenant.setPhoneNumber(phoneNumber);
    tenant.setEmail(StringUtils.trimToNull(request.email()));

    try
    {
      tenant = tenantRepository.saveAndFlush(tenant);
    }
    catch (DataIntegrityViolationException ex)
    {
      throw new ResourceExistException("Tenant profile already exists for this user or phone number.");
    }
    return toTenantDetails(tenant);
  }

  public TenantDetailsDTO getTenantDetailsByUserAccountId(Long userAccountId)
  {
    return tenantRepository.findByUserAccountId(userAccountId)
      .map(this::toTenantDetails)
      .orElseThrow(() -> new ResourceNotFoundException("Tenant not found for userAccountId: " + userAccountId));
  }

  public TenantDetailsDTO updateTenant(Long id, UpdateTenantDTO dto)
  {
    if (dto.firstName() == null && dto.lastName() == null && dto.email() == null)
    {
      throw new TanteException("Provide at least one field to update.");
    }
    if (dto.firstName() != null && StringUtils.isBlank(dto.firstName()))
    {
      throw new TanteException("First name cannot be blank.");
    }
    if (dto.lastName() != null && StringUtils.isBlank(dto.lastName()))
    {
      throw new TanteException("Last name cannot be blank.");
    }

    Tenant tenant = tenantRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Tenant not found for id: " + id));

    if (dto.firstName() != null)
    {
      tenant.setFirstName(dto.firstName().trim());
    }
    if (dto.lastName() != null)
    {
      tenant.setLastName(dto.lastName().trim());
    }
    if (dto.email() != null)
    {
      tenant.setEmail(StringUtils.trimToNull(dto.email()));
    }

    return toTenantDetails(tenantRepository.save(tenant));
  }

  public TenantDetailsDTO updateTenantContact(Long id, TenantContactUpdateDTO dto)
  {
    Tenant tenant = tenantRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Tenant not found for id: " + id));

    tenant.setPhoneNumber(dto.phoneNumber());
    if (StringUtils.isNotBlank(dto.email())) {
      tenant.setEmail(dto.email());
    }
    tenant = tenantRepository.save(tenant);

    return toTenantDetails(tenant);
  }

  public TenantDetailsDTO updateTenantEmail(Long id, TenantEmailUpdateDTO dto)
  {
    Tenant tenant = tenantRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Tenant not found for id: " + id));

    if (dto.email() != null)
    {
      tenant.setEmail(dto.email());
      tenant = tenantRepository.save(tenant);
    }
    return toTenantDetails(tenant);
  }

  public TenantDetailsDTO updateTenantNames(Long id, TenantNamesUpdateDTO dto)
  {
    Tenant tenant = tenantRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Tenant not found for id: " + id));

    if (dto.firstName() != null)
    {
      tenant.setFirstName(dto.firstName());
    }
    if (dto.lastName() != null)
    {
      tenant.setLastName(dto.lastName());
    }
    if (dto.firstName() != null || dto.lastName() != null)
    {
      tenant = tenantRepository.save(tenant);
    }
    return toTenantDetails(tenant);
  }

  private TenantDetailsDTO toTenantDetails(Tenant tenant)
  {
    return new TenantDetailsDTO(
      tenant.getId(),
      tenant.getUserAccountId(),
      tenant.getFirstName(),
      tenant.getLastName(),
      tenant.getEmail(),
      tenant.getPhoneNumber()
    );
  }
}
