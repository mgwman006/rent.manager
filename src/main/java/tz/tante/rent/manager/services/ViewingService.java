package tz.tante.rent.manager.services;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.enums.TanteService;
import tz.tante.rent.manager.enums.ViewingBookingStatus;
import tz.tante.rent.manager.enums.ViewingOutcomeType;
import tz.tante.rent.manager.enums.ViewingPaymentStatus;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.messaging.models.NotificationDTO;
import tz.tante.rent.manager.messaging.notification.NotificationService;
import tz.tante.rent.manager.messaging.notification.enums.NotificationType;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.viewings.CreateGenericPaymentIntentDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.CreateViewingBookingDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.RecordViewingOutcomeDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.UpdateViewingPaymentStatusDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.ViewingBookingDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.ViewingOutcomeDetailsDTO;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.models.entities.ViewingBooking;
import tz.tante.rent.manager.models.entities.ViewingOutcome;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.repositories.ViewingBookingRepository;
import tz.tante.rent.manager.repositories.ViewingOutcomeRepository;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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

  private final ViewingBookingRepository viewingBookingRepository;
  private final ViewingOutcomeRepository viewingOutcomeRepository;
  private final RentalProfileRepository rentalProfileRepository;
  private final NotificationService notificationService;
  private final PaymentServiceClient paymentServiceClient;
  private final String publicBaseUrl;
  private final String tenantAppBaseUrl;
  private final String landlordAppBaseUrl;
  private final String listingsAppBaseUrl;
  private final Long paymentIntentExpiryMinutes;

  public ViewingService(
    ViewingBookingRepository viewingBookingRepository,
    ViewingOutcomeRepository viewingOutcomeRepository,
    RentalProfileRepository rentalProfileRepository,
    NotificationService notificationService,
    PaymentServiceClient paymentServiceClient,
    @Value("${rent.manager.api.base.url:http://localhost:8083}") String publicBaseUrl,
    @Value("${app.tenant.base-url}") String tenantAppBaseUrl,
    @Value("${app.landlord.base-url}") String landlordAppBaseUrl,
    @Value("${app.listings.base-url}") String listingsAppBaseUrl,
    @Value("${payment.intent.viewing-expiry-minutes}") Long paymentIntentExpiryMinutes
  ) {
    this.viewingBookingRepository = viewingBookingRepository;
    this.viewingOutcomeRepository = viewingOutcomeRepository;
    this.rentalProfileRepository = rentalProfileRepository;
    this.notificationService = notificationService;
    this.paymentServiceClient = paymentServiceClient;
    this.publicBaseUrl = publicBaseUrl;
    this.tenantAppBaseUrl = tenantAppBaseUrl;
    this.landlordAppBaseUrl = landlordAppBaseUrl;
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

    if (hasActiveBookingConflict(rentalProfile.getId(), request.startTime(), request.endTime()))
    {
      throw new TanteException("No agent is available for the requested time because of an overlapping active viewing.");
    }

    ViewingBooking booking = new ViewingBooking();
    booking.setReference("VB-" + UUID.randomUUID());
    booking.setRentalProfile(rentalProfile);
    booking.setUnitId(request.unitId());
    booking.setStartTime(request.startTime());
    booking.setEndTime(request.endTime());
    booking.setRequesterUserAccountId(request.requesterUserAccountId());
    booking.setServiceFee(request.serviceFee());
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
      """.formatted(landlordAppBaseUrl + "/rental-profile/viewings");
    String tenantMessage = """
      Your viewing booking has been submitted and is awaiting agent confirmation. Click the link below to view its status and take action.

      Booking yako ya kuangalia nyumba imetumwa na inasubiri uthibitisho wa wakala. Bonyeza kiungo hapa chini kuona hali yake na kuchukua hatua.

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
      throw new TanteException("Only agent-confirmed viewing bookings awaiting payment can be settled.");
    }

    booking.setPaymentStatus(ViewingPaymentStatus.PAID);
    booking.setStatus(ViewingBookingStatus.CONFIRMED);
    booking.setHoldExpiresAt(null);
  }

  private void applyPaymentFailed(ViewingBooking booking)
  {
    if (booking.getStatus() != ViewingBookingStatus.PENDING)
    {
      throw new TanteException("Only agent-confirmed viewing bookings awaiting payment can be marked as failed.");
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
      throw new TanteException("Only viewing bookings awaiting agent confirmation can be approved.");
    }

    if (booking.getServiceFee().compareTo(BigDecimal.ZERO) == 0)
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
      PaymentIntentDetailsDTO paymentIntentDetails = generatePaymentIntent(booking);
      booking.setPaymentStatus(ViewingPaymentStatus.AWAITING_PAYMENT);
      booking.setStatus(ViewingBookingStatus.PENDING);
      booking.setHoldExpiresAt(paymentIntentDetails.expiresAt());
      booking.setPaymentUrl(paymentIntentDetails.paymentLink());

      message = String.format(
        "Your viewing booking is confirmed by the agent. Click the link to complete payment before %s : %s",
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
    requestRefundIfPaid(booking, "Viewing booking cancelled");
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
    viewingOutcome.setRecordedAt(LocalDateTime.now(ZoneId.of("UTC")));
    viewingOutcome = viewingOutcomeRepository.save(viewingOutcome);

    switch (request.outcome()) {
      case COMPLETED -> booking.setStatus(ViewingBookingStatus.CLOSED);
      case AGENT_ABSENT, TENANT_ABSENT, UNIT_NOT_AVAILABLE -> booking.setStatus(ViewingBookingStatus.CANCELLED);
      case RESCHEDULED -> booking.setStatus(ViewingBookingStatus.RESCHEDULED);
      default -> throw new TanteException("Unsupported viewing outcome type: " + request.outcome());
    }

    booking.setOutcome(viewingOutcome);
    if (booking.getStatus() == ViewingBookingStatus.CANCELLED)
    {
      requestRefundIfPaid(booking, "Viewing outcome: " + request.outcome());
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

  private void requestRefundIfPaid(ViewingBooking booking, String reason)
  {
    if (booking.getPaymentStatus() == ViewingPaymentStatus.PAID)
    {
      try
      {
        paymentServiceClient.requestRefund(booking.getReference(), reason);
      }
      catch (Exception exception)
      {
        log.error("Could not request refund for booking {}: {}", booking.getReference(), exception.getMessage());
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

  private PaymentIntentDetailsDTO generatePaymentIntent(ViewingBooking booking)
  {
    PaymentIntentDetailsDTO intent = null;
    try
    {
      ApiResponse<PaymentIntentDetailsDTO> response = paymentServiceClient.generatePaymentIntent(
        new CreateGenericPaymentIntentDTO(
          booking.getServiceFee(),
          "TZS",
          TanteService.VIEWING_BOOKING,
          booking.getReference(),
          generateCallbackUrl(),
          paymentIntentExpiryMinutes
        )
      );
      intent = unwrapResponse(response);
    }
    catch (Exception ex)
    {
      log.warn("Unable to fetch tantepay payment URL for booking {}: {}", booking.getReference(), ex.getMessage());
    }
    return intent;
  }

  private String generateCallbackUrl()
  {
    return publicBaseUrl +"/rent-manager"+ "/v1/viewings/payment/callback";
  }


  private <T> T unwrapResponse(ApiResponse<T> response)
  {
    if (response == null || !response.isSuccess() || response.getData() == null)
    {
      String message = response != null && response.getMessage() != null ? response.getMessage() : "Unable to process response.";
      throw new TanteException(message);
    }
    return response.getData();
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
      booking.getServiceFee(),
      booking.getPaymentStatus(),
      booking.getPaymentUpdatedAt(),
      booking.getHoldExpiresAt(),
      booking.getPaymentUrl(),
      booking.getNotes(),
      outcome
    );
  }
}
