package tz.tante.rent.manager.services;

import feign.FeignException;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import tz.tante.rent.manager.enums.*;
import tz.tante.rent.manager.exceptions.PaymentServiceException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.messaging.models.NotificationDTO;
import tz.tante.rent.manager.messaging.notification.NotificationService;
import tz.tante.rent.manager.messaging.notification.enums.NotificationType;
import tz.tante.rent.manager.models.dtos.requests.viewings.*;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileVirtualAccountDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.ViewingBookingDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.ViewingOutcomeDetailsDTO;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.models.entities.Tenant;
import tz.tante.rent.manager.models.entities.ViewingBooking;
import tz.tante.rent.manager.models.entities.ViewingOutcome;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.repositories.TenantRepository;
import tz.tante.rent.manager.repositories.ViewingBookingRepository;
import tz.tante.rent.manager.repositories.ViewingOutcomeRepository;
import tz.tante.rent.manager.services.tantepay.TantePayService;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static java.time.ZoneOffset.UTC;

@Service
@Slf4j
public class ViewingService
{
  /**
   * Constants
   */
  private static final String NOT_FOUND = " Not found.";
  private static final Set<ViewingBookingStatus> AGENT_HIDDEN_STATUSES = Set.of(
    ViewingBookingStatus.EXPIRED
  );
  private static final BigDecimal TRANSACTION_FEE_RATE = new BigDecimal("0.10");
  private static final String REFUND_REASON = "Viewing booking cancelled";

  private final TantePayService tantePayService;
  private final ViewingBookingRepository viewingBookingRepository;
  private final TenantRepository tenantRepository;
  private final ViewingOutcomeRepository viewingOutcomeRepository;
  private final RentalProfileRepository rentalProfileRepository;
  private final NotificationService notificationService;
  private final String publicBaseUrl;
  private final String tenantAppBaseUrl;
  private final String landlordAppBaseUrl;
  private final String agentAppBaseUrl;
  private final String listingsAppBaseUrl;
  private final Long paymentIntentExpiryMinutes;

  public ViewingService(
    TantePayService tantePayService,
    ViewingBookingRepository viewingBookingRepository,
    TenantRepository tenantRepository,
    ViewingOutcomeRepository viewingOutcomeRepository,
    RentalProfileRepository rentalProfileRepository,
    NotificationService notificationService,
    @Value("${rent.manager.api.base.url}") String publicBaseUrl,
    @Value("${app.tenant.base-url}") String tenantAppBaseUrl,
    @Value("${app.landlord.base-url}") String landlordAppBaseUrl,
    @Value("${app.agent.base-url}") String agentAppBaseUrl,
    @Value("${app.listings.base-url}") String listingsAppBaseUrl,
    @Value("${payment.intent.viewing-expiry-minutes}") Long paymentIntentExpiryMinutes
  ) {
    this.tantePayService = tantePayService;
    this.viewingBookingRepository = viewingBookingRepository;
    this.tenantRepository = tenantRepository;
    this.viewingOutcomeRepository = viewingOutcomeRepository;
    this.rentalProfileRepository = rentalProfileRepository;
    this.notificationService = notificationService;
    this.publicBaseUrl = publicBaseUrl;
    this.tenantAppBaseUrl = tenantAppBaseUrl;
    this.landlordAppBaseUrl = landlordAppBaseUrl;
    this.agentAppBaseUrl = agentAppBaseUrl;
    this.listingsAppBaseUrl = listingsAppBaseUrl;
    this.paymentIntentExpiryMinutes = paymentIntentExpiryMinutes;
  }

  @Transactional
  public ViewingBookingDetailsDTO createViewingBooking(CreateViewingBookingDTO request)
  {
    if (request.startTime().isAfter(request.endTime()) || request.startTime().isEqual(request.endTime()))
    {
      throw new TanteException("Viewing start time must be before end time.");
    }

    if (request.serviceFee().compareTo(BigDecimal.ZERO) < 0)
    {
      throw new TanteException("Viewing fee cannot be negative.");
    }

    RentalProfile rentalProfile = rentalProfileRepository.findById(request.rentalProfileId())
      .orElseThrow(() -> new ResourceNotFoundException("Rental profile with ID " + request.rentalProfileId() + NOT_FOUND));
    RentalProfileSubType subtype = rentalProfile.getRentalProfileSubType();
    if (subtype == null)
    {
      throw new TanteException("Rental profile subtype is invalid.");
    }
    String profileAppBaseUrl = switch (subtype)
    {
      case AGENT -> agentAppBaseUrl;
      case OWNER -> landlordAppBaseUrl;
    };

    if (hasActiveBookingConflict(rentalProfile.getId(), request.startTime(), request.endTime()))
    {
      throw new TanteException("The selected profile is unavailable because of an overlapping active viewing.");
    }

    ViewingBooking booking = new ViewingBooking();
    booking.setReference("VB-" + UUID.randomUUID());
    booking.setRentalProfile(rentalProfile);
    booking.setUnitId(request.unitId());
    booking.setStartTime(request.startTime());
    booking.setEndTime(request.endTime());
    booking.setRequesterUserAccountId(request.requesterUserAccountId());
    booking.setFee(request.serviceFee());
    booking.setRequesterPhoneNumber(request.requesterPhoneNumber());
    booking.setNotes(request.notes());
    booking.setStatus(ViewingBookingStatus.DRAFT);
    booking = viewingBookingRepository.save(booking);

    if (request.serviceFee().compareTo(BigDecimal.ZERO) == 0)
    {
      booking.setPaymentStatus(ViewingPaymentStatus.NOT_REQUIRED);
    }
    else
    {
      booking.setPaymentStatus(ViewingPaymentStatus.AWAITING_AGENT_CONFIRMATION);
    }

    ViewingBooking savedBooking = viewingBookingRepository.save(booking);
    String landlordMessage = """
      You have a new viewing booking.Open your app or Click the link below to view its status and take action.

      Umepata booking ya kuangalia nyumba. Ingia kwenye app au bonyeza kiungo hapa chini kuona hali yake na kuchukua hatua.

      %s
      """.formatted(profileAppBaseUrl + "/rental-profile/viewings");
    String tenantMessage = """
      Your viewing booking has been submitted and is awaiting confirmation by the owner or agent. Click the link below to view its status and take action.

      Booking yako ya kuangalia nyumba imetumwa na inasubiri uthibitisho wa mmiliki au wakala. Bonyeza kiungo hapa chini kuona hali yake na kuchukua hatua.

      %s
      """.formatted(bookingDetailsUrl(savedBooking));
    notificationService.createPendingNotification(createViewingBookingNotification(
      rentalProfile.getPhoneNumber(), landlordMessage, savedBooking
    ));
    notificationService.createPendingNotification(createViewingBookingNotification(
      savedBooking.getRequesterPhoneNumber(), tenantMessage, savedBooking
    ));
    return toBookingDetails(savedBooking);
  }

  @Transactional
  public ViewingBookingDetailsDTO handlePaymentIntentCallback(PaymentIntentDetailsDTO intent)
  {
    if (intent == null || intent.serviceReferenceNumber() == null || intent.serviceReferenceNumber().isBlank())
    {
      throw new TanteException("Payment callback reference is required.");
    }
    if (intent.status() == null)
    {
      throw new TanteException("Payment callback status is required.");
    }

    ViewingPaymentStatus paymentStatus = mapPaymentIntentStatus(intent.status().name());
    return updatePaymentStatus(
      intent.serviceReferenceNumber(),
      new UpdateViewingPaymentStatusDTO(paymentStatus, null)
    );
  }

  private ViewingPaymentStatus mapPaymentIntentStatus(String status)
  {
    return switch (status.trim().toUpperCase())
    {
      case "PAID", "SUCCESS", "SUCCESSFUL", "SETTLED", "COMPLETED" -> ViewingPaymentStatus.PAID;
      case "FAILED", "FAILURE", "CANCELLED", "CANCELED", "EXPIRED" -> ViewingPaymentStatus.FAILED;
      case "REFUNDED", "REVERSED" -> ViewingPaymentStatus.REFUNDED;
      default -> throw new TanteException("Unsupported payment intent status: " + status);
    };
  }

  @Transactional
  public ViewingBookingDetailsDTO updatePaymentStatus(String bookingReference, UpdateViewingPaymentStatusDTO request)
  {
    ViewingBooking booking = findBookingByReference(bookingReference);

    if (booking.getPaymentStatus() == request.paymentStatus())
    {
      return toBookingDetails(booking);
    }

    switch (request.paymentStatus())
    {
      case PAID -> applyPaymentSucceeded(booking);
      case FAILED -> applyPaymentFailed(booking);
      case REFUNDED -> booking.setPaymentStatus(ViewingPaymentStatus.REFUNDED);
      default -> throw new TanteException("Unsupported viewing payment status update: " + request.paymentStatus());
    }

    booking.setPaymentUpdatedAt(LocalDateTime.now(ZoneId.of("UTC")));
    ViewingBooking savedBooking = viewingBookingRepository.save(booking);
    return toBookingDetails(savedBooking);
  }

  private NotificationDTO createViewingBookingNotification(String phoneNumber, String message, ViewingBooking booking)
  {
    return new NotificationDTO(
      TanteService.VIEWING_BOOKING.name(),
      message,
      NotificationType.SMS,
      phoneNumber,
      null,
      booking.getReference(),
      TanteService.VIEWING_BOOKING.name()
    );
  }

  private String bookingDetailsUrl(ViewingBooking booking)
  {
    return UriComponentsBuilder.fromUri(URI.create(tenantAppBaseUrl))
      .pathSegment("viewings", UriUtils.encode(booking.getReference(), StandardCharsets.UTF_8))
      .build(true)
      .toUriString();
  }

  private void applyPaymentSucceeded(ViewingBooking booking)
  {
    if (booking.getStatus() != ViewingBookingStatus.PENDING)
    {
      throw new TanteException("Only approved viewing bookings awaiting payment can be settled.");
    }

    booking.setPaymentStatus(ViewingPaymentStatus.PAID);
    booking.setStatus(ViewingBookingStatus.CONFIRMED);
    booking.setHoldExpiresAt(null);
  }

  private void applyPaymentFailed(ViewingBooking booking)
  {
    if (booking.getStatus() != ViewingBookingStatus.PENDING)
    {
      throw new TanteException("Only approved viewing bookings awaiting payment can be marked as failed.");
    }

    booking.setPaymentStatus(ViewingPaymentStatus.FAILED);
  }

  @Scheduled(fixedDelayString = "${viewing.booking.hold-scan-ms:60000}")
  @Transactional
  public int expireStaleDrafts()
  {
    List<ViewingBooking> staleDrafts = viewingBookingRepository.findByStatusAndHoldExpiresAtBefore(ViewingBookingStatus.DRAFT, LocalDateTime.now(ZoneId.of("UTC")));

    staleDrafts.forEach(booking -> {
      booking.setStatus(ViewingBookingStatus.EXPIRED);
      booking.setHoldExpiresAt(null);
      viewingBookingRepository.save(booking);
    });

    return staleDrafts.size();
  }

  public List<ViewingBookingDetailsDTO> getBookingsByRequester(Long requesterUserAccountId)
  {
    return viewingBookingRepository.findByRequesterUserAccountId(requesterUserAccountId).stream()
      .sorted(Comparator.comparing(ViewingBooking::getStartTime).reversed())
      .map(this::toBookingDetails)
      .toList();
  }

  public List<ViewingBookingDetailsDTO> getBookingsByRentalProfile(Long rentalProfileId)
  {
    return viewingBookingRepository.findByRentalProfileIdAndStatusNotIn(rentalProfileId, AGENT_HIDDEN_STATUSES).stream()
      .sorted(Comparator.comparing(ViewingBooking::getStartTime))
      .map(this::toBookingDetails)
      .toList();
  }

  public ViewingBookingDetailsDTO getBooking(Long bookingId)
  {
    return toBookingDetails(findBooking(bookingId));
  }

  public ViewingBookingDetailsDTO getBookingByReference(String reference)
  {
    return toBookingDetails(findBookingByReference(reference));
  }

  @Transactional
  public ViewingBookingDetailsDTO approveBooking(Long bookingId)
  {
    String message;
    ViewingBooking booking = findBooking(bookingId);

    if (booking.getStatus() != ViewingBookingStatus.DRAFT)
    {
      throw new TanteException("Only viewing bookings awaiting confirmation can be approved.");
    }

    if (booking.getFee().compareTo(BigDecimal.ZERO) == 0)
    {
      booking.setPaymentStatus(ViewingPaymentStatus.NOT_REQUIRED);
      booking.setStatus(ViewingBookingStatus.CONFIRMED);
      message = """
        Your viewing booking is confirmed. No payment is required. Click the link below for more details.

        Booking yako ya kuangalia nyumba imethibitishwa. Hakuna malipo yanayohitajika. Bonyeza kiungo hapa chini kwa maelezo zaidi.

        %s
        """.formatted(bookingDetailsUrl(booking));
    }
    else
    {
      PaymentIntentDetailsDTO paymentIntentDetails = tantePayService.generatePaymentIntent(booking, generateCallbackUrl(), paymentIntentExpiryMinutes);
      booking.setPaymentStatus(ViewingPaymentStatus.AWAITING_PAYMENT);
      booking.setStatus(ViewingBookingStatus.PENDING);
      booking.setHoldExpiresAt(paymentIntentDetails.expiresAt());
      booking.setPaymentUrl(paymentIntentDetails.paymentLink());

      message = String.format(
        "Your viewing booking is confirmed by the owner or agent. Click the link to complete payment before %s : %s",
        paymentIntentDetails.expiresAt(),
        paymentIntentDetails.paymentLink()
      );
    }

    booking = viewingBookingRepository.save(booking);
    notificationService.createPendingNotification(createViewingBookingNotification(
      booking.getRequesterPhoneNumber(), message, booking
    ));
    return toBookingDetails(booking);
  }

  @Transactional
  public ViewingBookingDetailsDTO rejectBooking(Long bookingId)
  {
    ViewingBooking booking = findBooking(bookingId);

    if (booking.getStatus() != ViewingBookingStatus.DRAFT)
    {
      throw new TanteException("This viewing booking cannot be rejected from its current status.");
    }

    booking.setStatus(ViewingBookingStatus.REJECTED);
    return toBookingDetails(viewingBookingRepository.save(booking));
  }

  @Transactional
  public ViewingBookingDetailsDTO cancelBooking(Long bookingId)
  {
    ViewingBooking booking = findBooking(bookingId);

    if (booking.getStatus() != ViewingBookingStatus.CONFIRMED)
    {
      throw new TanteException("This viewing booking cannot be cancelled from its current status.");
    }

    booking.setStatus(ViewingBookingStatus.CANCELLED);
    if (booking.getPaymentStatus() == ViewingPaymentStatus.PAID)
    {
      scheduleRefund(booking);
    }
    return toBookingDetails(viewingBookingRepository.save(booking));
  }

  @Transactional
  public ViewingBookingDetailsDTO recordOutcome(Long bookingId, RecordViewingOutcomeDTO request)
  {
    ViewingBooking booking = findBooking(bookingId);

    if (booking.getStatus() != ViewingBookingStatus.CONFIRMED)
    {
      throw new TanteException("Only confirmed viewing bookings can have an outcome recorded.");
    }

    ViewingOutcome viewingOutcome = new ViewingOutcome();
    viewingOutcome.setBooking(booking);
    viewingOutcome.setType(request.outcome());
    viewingOutcome.setNotes(request.notes());
    viewingOutcome.setRecordedAt(LocalDateTime.now(ZoneId.of(UTC.getId())));
    viewingOutcome = viewingOutcomeRepository.save(viewingOutcome);

    switch (request.outcome()) {
      case COMPLETED -> booking.setStatus(ViewingBookingStatus.CLOSED);
      case AGENT_ABSENT, TENANT_ABSENT, UNIT_NOT_AVAILABLE -> booking.setStatus(ViewingBookingStatus.CANCELLED);
      case RESCHEDULED -> booking.setStatus(ViewingBookingStatus.RESCHEDULED);
      default -> throw new TanteException("Unsupported viewing outcome type: " + request.outcome());
    }

    booking.setOutcome(viewingOutcome);
    if (booking.getStatus() == ViewingBookingStatus.CANCELLED && booking.getPaymentStatus() == ViewingPaymentStatus.PAID)
    {
      scheduleRefund(booking);
    }
    ViewingBooking savedBooking = viewingBookingRepository.save(booking);
    if (request.outcome() == ViewingOutcomeType.COMPLETED)
    {
      String message = """
        Your viewing is complete. If you are interested in the unit, use the link below to apply for a lease.

        Umefanikiwa kuangalia nyumba. Ikiwa unaipenda, tumia kiungo hapa chini kuomba mkataba wa upangaji.

        %s
        """.formatted(UriComponentsBuilder.fromUriString(listingsAppBaseUrl)
        .pathSegment("units", savedBooking.getUnitId().toString()).build().toUriString());
      notificationService.createPendingNotification(createViewingBookingNotification(
        savedBooking.getRequesterPhoneNumber(), message, savedBooking
      ));
    }
    return toBookingDetails(savedBooking);
  }

  private void scheduleRefund(ViewingBooking booking)
  {
    booking.setPaymentStatus(ViewingPaymentStatus.REFUND_SCHEDULED);
    booking.setPaymentUpdatedAt(LocalDateTime.now(UTC));
  }

  @Scheduled(fixedDelayString = "${viewing.refund.scan-ms:60000}")
  public void requestScheduledRefunds()
  {
    List<ViewingBooking> bookings = viewingBookingRepository.findByPaymentStatus(ViewingPaymentStatus.REFUND_SCHEDULED);
    for (ViewingBooking booking : bookings)
    {
      try
      {
        Tenant tenant = tenantRepository.findByUserAccountId(booking.getRequesterUserAccountId())
          .orElseThrow(() -> new ResourceNotFoundException("Tenant for viewing booking " + booking.getReference() + NOT_FOUND));
        tantePayService.requestRefund(booking, tenant.getId(), REFUND_REASON);

        booking.setPaymentStatus(ViewingPaymentStatus.REFUNDED);
        booking.setPaymentUpdatedAt(LocalDateTime.now(UTC));
        viewingBookingRepository.save(booking);
      }
      catch (PaymentServiceException | FeignException | DataAccessException | TransactionException exception)
      {
        log.error("Error requesting refund for viewing booking with ID {}: {}", booking.getId(), exception.getMessage(), exception);
      }
    }
  }

  private ViewingBooking findBooking(Long bookingId)
  {
    return viewingBookingRepository.findById(bookingId)
      .orElseThrow(() -> new ResourceNotFoundException("Viewing booking with ID " + bookingId + " not found."));
  }

  private ViewingBooking findBookingByReference(String reference)
  {
    return viewingBookingRepository.findByReference(reference)
      .orElseThrow(() -> new ResourceNotFoundException("Viewing booking " + reference + " not found."));
  }

  private boolean hasActiveBookingConflict(Long rentalProfileId, LocalDateTime startTime, LocalDateTime endTime)
  {
    LocalDateTime now = LocalDateTime.now(ZoneId.of("UTC"));
    return viewingBookingRepository.findByRentalProfileId(rentalProfileId).stream()
      .filter(booking -> holdsTheSlot(booking, now))
      .anyMatch(booking -> startTime.isBefore(booking.getEndTime()) && endTime.isAfter(booking.getStartTime()));
  }

  private String generateCallbackUrl()
  {
    return publicBaseUrl +"/rent-manager"+ "/v1/viewings/payment/callback";
  }

  private boolean holdsTheSlot(ViewingBooking booking, LocalDateTime now)
  {
    boolean isHoldingSlot = false;
    if (booking.getStatus() == ViewingBookingStatus.PENDING || booking.getStatus() == ViewingBookingStatus.CONFIRMED)
    {
      isHoldingSlot = true;
    }
    else if (booking.getStatus() == ViewingBookingStatus.DRAFT)
    {
      isHoldingSlot = booking.getHoldExpiresAt() != null && booking.getHoldExpiresAt().isAfter(now);
    }

    return isHoldingSlot;
  }

  private ViewingBookingDetailsDTO toBookingDetails(ViewingBooking booking)
  {
    ViewingOutcomeDetailsDTO outcome = null;
    if (booking.getOutcome() != null)
    {
      outcome = new ViewingOutcomeDetailsDTO(
        booking.getOutcome().getId(),
        booking.getId(),
        booking.getOutcome().getType(),
        booking.getOutcome().getNotes(),
        booking.getOutcome().getRecordedAt()
      );
    }

    return new ViewingBookingDetailsDTO(
      booking.getId(),
      booking.getReference(),
      booking.getRentalProfile() != null ? booking.getRentalProfile().getId() : null,
      booking.getUnitId(),
      booking.getStartTime(),
      booking.getEndTime(),
      booking.getRequesterUserAccountId(),
      booking.getStatus(),
      booking.getFee(),
      booking.getPaymentStatus(),
      booking.getPaymentUpdatedAt(),
      booking.getHoldExpiresAt(),
      booking.getPaymentUrl(),
      booking.getNotes(),
      outcome
    );
  }

  @Scheduled(fixedDelayString = "${viewing.settlement.scan-ms:60000}")
  @Transactional
  public void settleCompletedViewings()
  {

    List<ViewingBooking> bookings = viewingBookingRepository.findByStatus(ViewingBookingStatus.CLOSED);
    for (ViewingBooking booking : bookings)
    {
      try
      {
        BigDecimal settlementAmount = calculateSettlementAmount(booking.getFee());
        if (settlementAmount.signum() > 0)
        {
          Long rentalProfileId = booking.getRentalProfile().getId();
          RentalProfileVirtualAccountDetailsDTO virtualAccount = tantePayService.getRentalProfileVirtualAccount(rentalProfileId);

          if (virtualAccount != null)
          {
            VirtualAccountTransactionDTO creditRequest = new VirtualAccountTransactionDTO(settlementAmount, Currency.TZS, VirtualAccountEntryType.CREDIT);
            tantePayService.creditRentalProfileVirtualAccount(virtualAccount.id(), rentalProfileId, booking.getReference(), creditRequest);
          }
        }
        booking.setStatus(ViewingBookingStatus.SETTLED);
        booking.setSettlementFee(settlementAmount);
        booking.setSettledAt(java.time.LocalDateTime.now(UTC));
        viewingBookingRepository.save(booking);
      }
      catch (PaymentServiceException | FeignException | DataAccessException | TransactionException exception)
      {
        log.error("Error settling viewing booking with ID {}: {}", booking.getId(), exception.getMessage(), exception);
      }
    }
  }

  static BigDecimal calculateSettlementAmount(BigDecimal serviceFee)
  {
    BigDecimal fee = serviceFee.multiply(TRANSACTION_FEE_RATE);
    return serviceFee.subtract(fee);
  }
}
