package tz.tante.rent.manager.services;

import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.tante.rent.manager.enums.LeaseInitiator;
import tz.tante.rent.manager.enums.LeaseStatus;
import tz.tante.rent.manager.enums.LeaseInvitationStatus;
import tz.tante.rent.manager.exceptions.ResourceExistException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.messaging.models.NotificationDTO;
import tz.tante.rent.manager.messaging.notification.NotificationService;
import tz.tante.rent.manager.messaging.notification.enums.NotificationType;
import tz.tante.rent.manager.models.dtos.requests.leaseinvitation.LeaseInvitationCreateDTO;
import tz.tante.rent.manager.models.dtos.responses.LeaseInvitationDetailsDTO;
import tz.tante.rent.manager.models.entities.Lease;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.models.entities.Tenant;
import tz.tante.rent.manager.models.entities.LeaseInvitation;
import tz.tante.rent.manager.repositories.LeaseRepository;
import tz.tante.rent.manager.repositories.LeaseInvitationRepository;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.repositories.TenantRepository;
import tz.tante.rent.manager.utilities.Utils;

import static tz.tante.rent.manager.utilities.Constant.TENANT_NOT_FOUND_BY_TOKEN_MESSAGE;


import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;


@Service
@RequiredArgsConstructor
@Setter
public class LeaseInvitationService
{
  private final LeaseInvitationRepository leaseInvitationRepository;
  private final LeaseRepository leaseRepository;
  private final TenantRepository tenantRepository;
  private final RentalProfileRepository rentalProfileRepository;
  private final LeaseInvitationStatusUpdateService leaseInvitationStatusUpdateService;
  private final NotificationService notificationService;

  @Value("${app.tenant.base-url}")
  private String tenantAppBaseUrl;

  @Value("${app.landlord.base-url}")
  private String landlordAppBaseUrl;

  @Value("${app.tenant.invitation-path}")
  private String tenantInvitationPath;

  @Value("${app.landlord.invitation-path}")
  private String landlordInvitationPath;

  public LeaseInvitation createLeaseInvitation(String firstName, String lastName, String phoneNumber, Lease lease)
  {
    LocalDateTime now = LocalDateTime.now(ZoneId.of("UTC"));
    LeaseInvitation leaseInvitation = new LeaseInvitation();
    leaseInvitation.setFirstName(firstName);
    leaseInvitation.setLastName(lastName);
    leaseInvitation.setPhoneNumber(Utils.normalizePhone(phoneNumber));
    leaseInvitation.setCreatedAt(now);
    leaseInvitation.setExpiresAt(now.plusDays(7));
    leaseInvitation.setSentAt(now);
    leaseInvitation.setStatus(LeaseInvitationStatus.SENT);
    leaseInvitation.setMessage(buildInvitationMessage(leaseInvitation, lease));

    lease.addInvitation(leaseInvitation);

    return leaseInvitation;
  }

  public String buildInvitationMessage(LeaseInvitation invitation, Lease lease)
  {
    boolean isTenantInvited = lease.getInitiatedBy() == LeaseInitiator.LANDLORD;
    String reviewUrl = isTenantInvited
      ? buildInvitationUrl(invitation, tenantAppBaseUrl, tenantInvitationPath)
      : buildInvitationUrl(invitation, landlordAppBaseUrl, landlordInvitationPath);

    return String.format(
      "Hi %s %s, you have a lease invitation for %s review. View it here: %s",
      invitation.getFirstName(),
      invitation.getLastName(),
      isTenantInvited ? "tenant" : "landlord",
      reviewUrl
    );
  }

  private String buildInvitationUrl(LeaseInvitation invitation, String baseUrl, String invitationPath)
  {
    String normalizedBaseUrl = baseUrl + invitationPath;
    return normalizedBaseUrl + "/" + invitation.getToken();
  }

  public LeaseInvitationDetailsDTO createInvitation(LeaseInvitationCreateDTO request)
  {
    Lease lease = leaseRepository.findById(request.leaseId())
      .orElseThrow(() -> new ResourceNotFoundException("Lease not found with id: " + request.leaseId()));

    if (lease.getStatus() != LeaseStatus.PENDING_LANDLORD_APPROVAL && lease.getStatus() != LeaseStatus.PENDING_TENANT_APPROVAL)
    {
      throw new ResourceExistException("Cannot create invitation for a lease that is not in a pending state or already has a tenant assigned.");
    }

    LeaseInvitation leaseInvitation = createLeaseInvitation(
      request.firstName(),
      request.lastName(),
      request.phoneNumber(),
      lease
    );

    leaseInvitation = leaseInvitationRepository.save(leaseInvitation);
    NotificationDTO notificationDTO = new NotificationDTO(
      "Lease invitation",
      leaseInvitation.getMessage(),
      NotificationType.SMS,
      leaseInvitation.getPhoneNumber(),
      leaseInvitation.getEmail(),
      "LEASE_INVITATION",
      String.valueOf(leaseInvitation.getId())
    );
    notificationService.createPendingNotification(notificationDTO);

    return mapInvitationToDTO(lease.getId(), leaseInvitation);
  }

  @Transactional
  public void tenantAcceptInvitationInitiatedByLandlord(UUID invitationToken, Long userAccountId)
  {
    LeaseInvitation invitation = leaseInvitationRepository.findByToken(invitationToken)
      .orElseThrow(() -> new ResourceNotFoundException(TENANT_NOT_FOUND_BY_TOKEN_MESSAGE + invitationToken));

    if (invitation.getStatus() != LeaseInvitationStatus.SENT && invitation.getStatus() != LeaseInvitationStatus.PENDING)
    {
      throw new ResourceExistException("Lease invitation has already been processed.");
    }

    Lease lease = invitation.getLease();
    if (lease.getStatus() != LeaseStatus.PENDING_TENANT_APPROVAL || lease.getTenant() != null)
    {
      throw new ResourceExistException("Lease is not in a pending state"+(lease.getTenant() != null ? " and tenant already assigned." : ""));
    }

    Tenant tenant = tenantRepository.findByUserAccountId(userAccountId).orElse(null);
    if (tenant == null)
    {
      try
      {
        tenant = new Tenant();
        tenant.setUserAccountId(userAccountId);
        tenant.setPhoneNumber(Utils.normalizePhone(invitation.getPhoneNumber()));
        tenant.setEmail(invitation.getEmail());
        tenant.setFirstName(invitation.getFirstName());
        tenant.setLastName(invitation.getLastName());
        tenant = tenantRepository.save(tenant);
      }
      catch (DataIntegrityViolationException ex)
      {
        tenant = tenantRepository.findByUserAccountId(userAccountId)
          .orElseThrow(() -> ex);
      }
    }


    lease.setTenant(tenant);
    leaseInvitationStatusUpdateService.updateLeaseAndUnitStatus(invitation, lease);
  }

  @Transactional
  public void landlordAcceptInvitationInitiatedByTenant(UUID invitationToken, Long id)
  {
    LeaseInvitation invitation = leaseInvitationRepository.findByToken(invitationToken)
      .orElseThrow(() -> new ResourceNotFoundException(TENANT_NOT_FOUND_BY_TOKEN_MESSAGE + invitationToken));

    if (invitation.getStatus() != LeaseInvitationStatus.SENT && invitation.getStatus() != LeaseInvitationStatus.PENDING)
    {
      throw new ResourceExistException("Lease invitation has already been processed.");
    }

    Lease lease = invitation.getLease();
    if (lease.getStatus() != LeaseStatus.PENDING_LANDLORD_APPROVAL && lease.getStatus() != LeaseStatus.PENDING)
    {
      throw new ResourceExistException("Lease is not in a pending state"+(lease.getRentalProfile() != null ? " and landlord already assigned." : ""));
    }

    RentalProfile rentalProfile = rentalProfileRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Rental profile not found with id: " + id));


    rentalProfile.addLease(lease);
    leaseInvitationStatusUpdateService.updateLeaseAndUnitStatus(invitation, lease);
  }

  private LeaseInvitationDetailsDTO mapInvitationToDTO(Long leaseId, LeaseInvitation invitation)
  {
    return new LeaseInvitationDetailsDTO(
      leaseId,
      invitation.getId(),
      invitation.getFirstName(),
      invitation.getLastName(),
      invitation.getPhoneNumber(),
      invitation.getEmail(),
      invitation.getToken(),
      invitation.getStatus(),
      invitation.getExpiresAt(),
      invitation.getAcceptedAt() != null ? invitation.getAcceptedAt() : null,
      invitation.getCreatedAt() != null ? invitation.getCreatedAt() : null
    );
  }

  public LeaseInvitationDetailsDTO getInvitationDetails(UUID invitationToken)
  {
    LeaseInvitation invitation = leaseInvitationRepository.findByToken(invitationToken)
      .orElseThrow(() -> new ResourceNotFoundException(TENANT_NOT_FOUND_BY_TOKEN_MESSAGE + invitationToken));

    return mapInvitationToDTO(invitation.getLease().getId(), invitation);
  }

  public List<LeaseInvitationDetailsDTO> getPendingInvitationsByPhoneNumber(String phoneNumber)
  {
    List<LeaseInvitation> invitations = leaseInvitationRepository.findByPhoneNumberAndStatus(Utils.normalizePhone(phoneNumber), LeaseInvitationStatus.SENT);
    return invitations.stream()
      .map(invitation -> mapInvitationToDTO(invitation.getLease().getId(), invitation))
      .toList();
  }
}
