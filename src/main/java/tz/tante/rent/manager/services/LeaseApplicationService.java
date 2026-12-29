package tz.tante.rent.manager.services;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.clients.PropertyManagerClient;
import tz.tante.rent.manager.enums.LeaseApplicationStatus;
import tz.tante.rent.manager.enums.RentalProfileSubType;
import tz.tante.rent.manager.enums.TanteService;
import tz.tante.rent.manager.enums.UnitStatus;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.LeaseApplicationCreateDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.CreateGenericPaymentIntentDTO;
import tz.tante.rent.manager.models.dtos.responses.LeaseApplicationDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.entities.LeaseApplication;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.messaging.models.NotificationDTO;
import tz.tante.rent.manager.messaging.notification.NotificationService;
import tz.tante.rent.manager.messaging.notification.enums.NotificationType;
import tz.tante.rent.manager.repositories.LeaseApplicationRepository;
import tz.tante.rent.manager.repositories.RentalProfileRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class LeaseApplicationService
{
  private static final ZoneId UTC = ZoneId.of("UTC");
  private static final BigDecimal HALF_RENT_THRESHOLD = BigDecimal.valueOf(500_000);
  private static final List<LeaseApplicationStatus> ACTIVE_STATUSES = List.of(
    LeaseApplicationStatus.AWAITING_PAYMENT,
    LeaseApplicationStatus.PAID
  );

  private final LeaseApplicationRepository applicationRepository;
  private final RentalProfileRepository rentalProfileRepository;
  private final PropertyManagerClient propertyManagerClient;
  private final PaymentServiceClient paymentServiceClient;
  private final NotificationService notificationService;
  private final String publicBaseUrl;
  private final Long paymentIntentExpiryMinutes;

  public LeaseApplicationService(
    LeaseApplicationRepository applicationRepository,
    RentalProfileRepository rentalProfileRepository,
    PropertyManagerClient propertyManagerClient,
    PaymentServiceClient paymentServiceClient,
    NotificationService notificationService,
    @Value("${rent.manager.api.base.url:http://localhost:8083}") String publicBaseUrl,
    @Value("${payment.intent.lease-application-expiry-minutes}") Long paymentIntentExpiryMinutes
  )
  {
    this.applicationRepository = applicationRepository;
    this.rentalProfileRepository = rentalProfileRepository;
    this.propertyManagerClient = propertyManagerClient;
    this.paymentServiceClient = paymentServiceClient;
    this.notificationService = notificationService;
    this.publicBaseUrl = publicBaseUrl;
    this.paymentIntentExpiryMinutes = paymentIntentExpiryMinutes;
  }

  @Transactional
  public LeaseApplicationDetailsDTO create(LeaseApplicationCreateDTO request)
  {
    Map<?, ?> unit = getUnit(request.unitId());
    RentalProfile profile = rentalProfileRepository.findById(request.rentalProfileId())
      .orElseThrow(() -> new ResourceNotFoundException("Rental profile not found."));
    validateUnitProfile(unit, profile);
    BigDecimal monthlyRent = getMonthlyRent(unit);

    LeaseApplication application = new LeaseApplication();
    application.setReference("LA-" + UUID.randomUUID());
    application.setRentalProfileId(request.rentalProfileId());
    application.setUnitId(request.unitId());
    application.setRequesterUserAccountId(request.requesterUserAccountId());
    application.setRequesterPhoneNumber(request.requesterPhoneNumber());
    application.setFirstName(request.firstName().trim());
    application.setLastName(request.lastName().trim());
    application.setIdNumber(request.idNumber() == null || request.idNumber().isBlank()
      ? null
      : request.idNumber().trim());
    application.setMonthlyRent(monthlyRent);
    application.setCommissionFee(calculateCommission(monthlyRent));
    application.setStatus(LeaseApplicationStatus.DRAFT);
    application.setNotes(request.notes());

    return toDetails(applicationRepository.save(application));
  }

  public List<LeaseApplicationDetailsDTO> getByRentalProfile(Long rentalProfileId)
  {
    return applicationRepository.findByRentalProfileIdOrderByCreatedAtDesc(rentalProfileId)
      .stream()
      .map(LeaseApplicationService::toDetails)
      .toList();
  }

  public List<LeaseApplicationDetailsDTO> getByRequester(Long requesterUserAccountId)
  {
    return applicationRepository.findByRequesterUserAccountIdOrderByCreatedAtDesc(requesterUserAccountId)
      .stream()
      .map(LeaseApplicationService::toDetails)
      .toList();
  }

  @Transactional
  public LeaseApplicationDetailsDTO approve(Long applicationId)
  {
    LeaseApplication application = find(applicationId);
    if (application.getStatus() != LeaseApplicationStatus.DRAFT)
    {
      throw new TanteException("Only draft applications can be approved.");
    }
    if (applicationRepository.existsByUnitIdAndStatusIn(application.getUnitId(), ACTIVE_STATUSES))
    {
      throw new TanteException("Another application for this unit is already active.");
    }

    PaymentIntentDetailsDTO intent = generatePaymentIntent(application);
    application.setStatus(LeaseApplicationStatus.AWAITING_PAYMENT);
    application.setPaymentExpiresAt(LocalDateTime.now(UTC).plusHours(24));
    application.setPaymentUrl(intent.paymentLink());

    LeaseApplication savedApplication = applicationRepository.save(application);
    notifyApplicant(savedApplication);
    return toDetails(savedApplication);
  }

  @Transactional
  public LeaseApplicationDetailsDTO reject(Long applicationId)
  {
    LeaseApplication application = find(applicationId);
    if (application.getStatus() != LeaseApplicationStatus.DRAFT)
    {
      throw new TanteException("Only draft applications can be rejected.");
    }
    application.setStatus(LeaseApplicationStatus.REJECTED);
    return toDetails(applicationRepository.save(application));
  }

  @Transactional
  public LeaseApplicationDetailsDTO complete(Long applicationId)
  {
    LeaseApplication application = find(applicationId);
    if (application.getStatus() != LeaseApplicationStatus.PAID)
    {
      throw new TanteException("Only paid applications can be finalized.");
    }

    propertyManagerClient.updateUnitStatus(application.getUnitId(), UnitStatus.OCCUPIED);
    application.setStatus(LeaseApplicationStatus.COMPLETED);
    return toDetails(applicationRepository.save(application));
  }

  @Transactional
  public LeaseApplicationDetailsDTO handlePaymentCallback(PaymentIntentDetailsDTO intent)
  {
    if (intent == null || intent.serviceReferenceNumber() == null)
    {
      throw new TanteException("Payment callback reference is required.");
    }

    LeaseApplication application = applicationRepository.findByReference(intent.serviceReferenceNumber())
      .orElseThrow(() -> new ResourceNotFoundException("Lease application not found."));

    if (intent.status() == null || !"PAID".equals(intent.status().name()))
    {
      return toDetails(application);
    }
    if (application.getStatus() != LeaseApplicationStatus.AWAITING_PAYMENT)
    {
      throw new TanteException("Only approved applications awaiting payment can be settled.");
    }
    if (application.getPaymentExpiresAt() != null
      && !application.getPaymentExpiresAt().isAfter(LocalDateTime.now(UTC)))
    {
      application.setStatus(LeaseApplicationStatus.EXPIRED);
      applicationRepository.save(application);
      throw new TanteException("The application payment window has expired.");
    }

    propertyManagerClient.updateUnitStatus(application.getUnitId(), UnitStatus.APPLICATION_IN_PROGRESS);
    application.setStatus(LeaseApplicationStatus.PAID);
    application.setPaidAt(LocalDateTime.now(UTC));
    application.setPaymentUrl(null);
    return toDetails(applicationRepository.save(application));
  }

  @Transactional
  public int expireUnpaidApplications()
  {
    List<LeaseApplication> expired = applicationRepository.findByStatusAndPaymentExpiresAtBefore(
      LeaseApplicationStatus.AWAITING_PAYMENT,
      LocalDateTime.now(UTC)
    );
    expired.forEach(application -> {
      application.setStatus(LeaseApplicationStatus.EXPIRED);
      application.setPaymentUrl(null);
    });
    applicationRepository.saveAll(expired);
    return expired.size();
  }

  private PaymentIntentDetailsDTO generatePaymentIntent(LeaseApplication application)
  {
    ApiResponse<PaymentIntentDetailsDTO> response = paymentServiceClient.generatePaymentIntent(
      new CreateGenericPaymentIntentDTO(
        application.getCommissionFee(),
        "TZS",
        TanteService.LEASE_APPLICATION,
        application.getReference(),
        publicBaseUrl + "/rent-manager/v1/lease-applications/payment/callback",
        paymentIntentExpiryMinutes
      )
    );
    if (response == null || !response.isSuccess() || response.getData() == null)
    {
      throw new TanteException("Unable to generate the lease application payment link.");
    }
    return response.getData();
  }

  private void notifyApplicant(LeaseApplication application)
  {
    String message = String.format(
      "Hi %s, your rental application %s is approved. Pay the TZS %s service fee within 24 hours to continue: %s",
      application.getFirstName(),
      application.getReference(),
      application.getCommissionFee().stripTrailingZeros().toPlainString(),
      application.getPaymentUrl()
    );
    notificationService.createPendingNotification(new NotificationDTO(
      "Rental application approved",
      message,
      NotificationType.SMS,
      application.getRequesterPhoneNumber(),
      null,
      application.getReference(),
      "LEASE_APPLICATION"
    ));
  }

  private Map<?, ?> getUnit(Long unitId)
  {
    Map<String, Object> response = propertyManagerClient.getUnitDetails(unitId);
    if (response == null || !Boolean.TRUE.equals(response.get("success"))
      || !(response.get("data") instanceof Map<?, ?> unit))
    {
      throw new TanteException("The property service returned invalid unit details.");
    }
    return unit;
  }

  private void validateUnitProfile(Map<?, ?> unit, RentalProfile profile)
  {
    RentalProfileSubType subtype = profile.getRentalProfileSubType();
    if (subtype == null)
    {
      throw new TanteException("Rental profile subtype is invalid.");
    }
    String key = subtype == RentalProfileSubType.AGENT ? "agents" : "owners";
    Object links = unit.get(key);
    if (!(links instanceof List<?> linkedProfiles))
    {
      throw new TanteException("The property service returned invalid unit " + key + ".");
    }
    boolean linked = false;
    for (Object value : linkedProfiles)
    {
      if (!(value instanceof Number number))
      {
        throw new TanteException("The property service returned invalid unit " + key + ".");
      }
      try
      {
        long id = new BigDecimal(number.toString()).longValueExact();
        if (id <= 0)
        {
          throw new TanteException("The property service returned invalid unit " + key + ".");
        }
        linked |= Long.valueOf(id).equals(profile.getId());
      }
      catch (ArithmeticException | NumberFormatException exception)
      {
        throw new TanteException("The property service returned invalid unit " + key + ".");
      }
    }
    if (!linked)
    {
      throw new TanteException("The selected " + subtype.name().toLowerCase(java.util.Locale.ROOT) + " is not linked to this unit.");
    }
  }

  private BigDecimal getMonthlyRent(Map<?, ?> unit)
  {
    Object rent = unit.get("rentAmount");
    if (!(rent instanceof Number number))
    {
      throw new TanteException("The unit rent amount is unavailable.");
    }
    return new BigDecimal(number.toString());
  }

  public static BigDecimal calculateCommission(BigDecimal monthlyRent)
  {
    return monthlyRent.compareTo(HALF_RENT_THRESHOLD) >= 0
      ? monthlyRent.multiply(BigDecimal.valueOf(0.5))
      : monthlyRent;
  }

  private LeaseApplication find(Long applicationId)
  {
    return applicationRepository.findById(applicationId)
      .orElseThrow(() -> new ResourceNotFoundException("Lease application not found."));
  }

  private static LeaseApplicationDetailsDTO toDetails(LeaseApplication application)
  {
    return new LeaseApplicationDetailsDTO(
      application.getId(),
      application.getReference(),
      application.getRentalProfileId(),
      application.getUnitId(),
      application.getRequesterUserAccountId(),
      application.getRequesterPhoneNumber(),
      application.getFirstName(),
      application.getLastName(),
      application.getIdNumber(),
      application.getMonthlyRent(),
      application.getCommissionFee(),
      application.getStatus(),
      application.getPaymentExpiresAt(),
      application.getPaymentUrl(),
      application.getPaidAt(),
      application.getNotes(),
      application.getCreatedAt()
    );
  }
}
