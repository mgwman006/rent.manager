package services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.enums.PaymentIntentStatus;
import tz.tante.rent.manager.enums.TanteService;
import tz.tante.rent.manager.enums.ViewingBookingStatus;
import tz.tante.rent.manager.enums.ViewingOutcomeType;
import tz.tante.rent.manager.enums.ViewingPaymentStatus;
import tz.tante.rent.manager.messaging.models.NotificationDTO;
import tz.tante.rent.manager.messaging.notification.NotificationService;
import tz.tante.rent.manager.messaging.notification.enums.NotificationType;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.viewings.CreateViewingBookingDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.RecordViewingOutcomeDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.models.entities.ViewingBooking;
import tz.tante.rent.manager.models.entities.ViewingOutcome;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.repositories.ViewingBookingRepository;
import tz.tante.rent.manager.repositories.ViewingOutcomeRepository;
import tz.tante.rent.manager.services.ViewingRefundNotifier;
import tz.tante.rent.manager.services.ViewingService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ViewingPaymentCallbackTest
{
  @Mock private ViewingBookingRepository viewingBookingRepository;
  @Mock private ViewingOutcomeRepository viewingOutcomeRepository;
  @Mock private RentalProfileRepository rentalProfileRepository;
  @Mock private NotificationService notificationService;
  @Mock private ViewingRefundNotifier viewingRefundNotifier;
  @Mock private PaymentServiceClient paymentServiceClient;

  private ViewingService viewingService;

  @BeforeEach
  void setUp()
  {
    viewingService = new ViewingService(
      viewingBookingRepository,
      viewingOutcomeRepository,
      rentalProfileRepository,
      notificationService,
      viewingRefundNotifier,
      paymentServiceClient,
      "https://api.tante.tz/rent-manager",
      "https://tenant.tante.tz",
      "https://landlord.tante.tz",
      "https://listings.tante.tz/",
      60L
    );
  }

  @Test
  void completedViewingNotifiesTenantOfLeaseApplication()
  {
    ViewingBooking booking = booking();
    booking.setStatus(ViewingBookingStatus.CONFIRMED);
    booking.setUnitId(4L);
    booking.setRequesterPhoneNumber("+255711111111");
    when(viewingBookingRepository.findById(1L)).thenReturn(Optional.of(booking));
    when(viewingOutcomeRepository.save(any(ViewingOutcome.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.recordOutcome(1L, new RecordViewingOutcomeDTO(ViewingOutcomeType.COMPLETED, null));

    assertEquals(ViewingBookingStatus.CLOSED, booking.getStatus());
    ArgumentCaptor<NotificationDTO> notification = ArgumentCaptor.forClass(NotificationDTO.class);
    verify(notificationService).createPendingNotification(notification.capture());
    assertEquals("+255711111111", notification.getValue().recipientPhoneNumber());
    assertEquals(NotificationType.SMS, notification.getValue().type());
    assertEquals(TanteService.VIEWING_BOOKING.name(), notification.getValue().title());
    assertEquals("VB-123", notification.getValue().referenceId());
    assertEquals(TanteService.VIEWING_BOOKING.name(), notification.getValue().referenceType());
    assertTrue(notification.getValue().message().contains("apply for a lease"));
    assertTrue(notification.getValue().message().contains("kuomba mkataba wa upangaji"));
    assertTrue(notification.getValue().message().stripTrailing().endsWith("https://listings.tante.tz/units/4"));
  }

  @ParameterizedTest
  @EnumSource(value = ViewingOutcomeType.class, mode = EnumSource.Mode.EXCLUDE, names = "COMPLETED")
  void otherViewingOutcomesDoNotSendLeaseApplicationNotification(ViewingOutcomeType outcome)
  {
    ViewingBooking booking = booking();
    booking.setStatus(ViewingBookingStatus.CONFIRMED);
    when(viewingBookingRepository.findById(1L)).thenReturn(Optional.of(booking));
    when(viewingOutcomeRepository.save(any(ViewingOutcome.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.recordOutcome(1L, new RecordViewingOutcomeDTO(outcome, null));

    verify(notificationService, never()).createPendingNotification(any());
  }

  @Test
  void creationNotificationsPlaceLinksAfterBothLanguages()
  {
    RentalProfile profile = new RentalProfile();
    profile.setId(1L);
    profile.setPhoneNumber("+255700000000");
    LocalDateTime start = LocalDateTime.of(2026, 12, 21, 10, 0);
    CreateViewingBookingDTO request = new CreateViewingBookingDTO(
      1L, 2L, start, start.plusHours(1), "+255711111111", 3L, BigDecimal.ZERO, null
    );
    when(rentalProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
    when(viewingBookingRepository.findByRentalProfileId(1L)).thenReturn(List.of());
    when(viewingBookingRepository.save(any(ViewingBooking.class))).thenAnswer(invocation -> invocation.getArgument(0));

    viewingService.createViewingBooking(request);

    ArgumentCaptor<NotificationDTO> notifications = ArgumentCaptor.forClass(NotificationDTO.class);
    verify(notificationService, times(2)).createPendingNotification(notifications.capture());
    NotificationDTO landlord = notifications.getAllValues().get(0);
    NotificationDTO tenant = notifications.getAllValues().get(1);
    assertEquals("+255700000000", landlord.recipientPhoneNumber());
    assertTrue(landlord.message().contains("Umepata booking ya kuangalia nyumba."));
    assertTrue(landlord.message().contains("Click the link below to view its status and take action."));
    assertTrue(landlord.message().contains("bonyeza kiungo hapa chini kuona hali yake na kuchukua hatua."));
    assertTrue(landlord.message().stripTrailing().endsWith("https://landlord.tante.tz/rental-profile/viewings"));
    assertEquals("+255711111111", tenant.recipientPhoneNumber());
    assertTrue(tenant.message().contains("Booking yako ya kuangalia nyumba"));
    assertTrue(tenant.message().contains("Click the link below to view its status and take action."));
    assertTrue(tenant.message().contains("Bonyeza kiungo hapa chini kuona hali yake na kuchukua hatua."));
    assertTrue(tenant.message().stripTrailing().endsWith("https://tenant.tante.tz/viewings/" + tenant.referenceId()));
    assertEquals(landlord.referenceId(), tenant.referenceId());
    assertEquals(TanteService.VIEWING_BOOKING.name(), landlord.title());
    assertEquals(TanteService.VIEWING_BOOKING.name(), tenant.title());
  }

  @Test
  void freeBookingApprovalConfirmsAndNotifiesTenant()
  {
    ViewingBooking booking = booking();
    booking.setStatus(ViewingBookingStatus.DRAFT);
    booking.setServiceFee(BigDecimal.ZERO);
    booking.setRequesterPhoneNumber("+255711111111");
    when(viewingBookingRepository.findById(1L)).thenReturn(Optional.of(booking));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.approveBooking(1L);

    assertEquals(ViewingBookingStatus.CONFIRMED, booking.getStatus());
    assertEquals(ViewingPaymentStatus.NOT_REQUIRED, booking.getPaymentStatus());
    ArgumentCaptor<NotificationDTO> notification = ArgumentCaptor.forClass(NotificationDTO.class);
    verify(notificationService).createPendingNotification(notification.capture());
    assertEquals(TanteService.VIEWING_BOOKING.name(), notification.getValue().title());
    assertEquals(NotificationType.SMS, notification.getValue().type());
    assertEquals("+255711111111", notification.getValue().recipientPhoneNumber());
    assertEquals("VB-123", notification.getValue().referenceId());
    assertEquals(TanteService.VIEWING_BOOKING.name(), notification.getValue().referenceType());
    assertTrue(notification.getValue().message().contains("booking is confirmed"));
    assertTrue(notification.getValue().message().contains("No payment is required"));
    assertTrue(notification.getValue().message().contains("Hakuna malipo yanayohitajika"));
    assertTrue(notification.getValue().message().stripTrailing().endsWith("https://tenant.tante.tz/viewings/VB-123"));
    verify(paymentServiceClient, never()).generatePaymentIntent(any());
  }

  @ParameterizedTest
  @MethodSource("tenantBaseUrls")
  void freeBookingLinkEncodesReferenceAndPreservesBaseUrl(String baseUrl, String expectedUrl)
  {
    viewingService = new ViewingService(
      viewingBookingRepository, viewingOutcomeRepository, rentalProfileRepository, notificationService,
      viewingRefundNotifier, paymentServiceClient, "https://api.tante.tz", baseUrl,
      "https://landlord.tante.tz", "https://listings.tante.tz", 60L
    );
    ViewingBooking booking = booking();
    booking.setReference("VB /?#+%;é");
    booking.setStatus(ViewingBookingStatus.DRAFT);
    booking.setServiceFee(BigDecimal.ZERO);
    when(viewingBookingRepository.findById(1L)).thenReturn(Optional.of(booking));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.approveBooking(1L);

    ArgumentCaptor<NotificationDTO> notification = ArgumentCaptor.forClass(NotificationDTO.class);
    verify(notificationService).createPendingNotification(notification.capture());
    assertTrue(notification.getValue().message().stripTrailing().endsWith(expectedUrl));
    assertEquals("VB /?#+%;é", notification.getValue().referenceId());
  }

  private static Stream<Arguments> tenantBaseUrls()
  {
    String reference = "VB%20%2F%3F%23%2B%25%3B%C3%A9";
    return Stream.of(
      Arguments.of("https://tenant.tante.tz", "https://tenant.tante.tz/viewings/" + reference),
      Arguments.of("https://tenant.tante.tz/", "https://tenant.tante.tz/viewings/" + reference),
      Arguments.of("https://tenant.tante.tz/app", "https://tenant.tante.tz/app/viewings/" + reference),
      Arguments.of("https://tenant.tante.tz/app/?source=a%2Fb#section",
        "https://tenant.tante.tz/app/viewings/" + reference + "?source=a%2Fb#section"),
      Arguments.of("https://tenant.tante.tz/a%20b?source=x+y",
        "https://tenant.tante.tz/a%20b/viewings/" + reference + "?source=x+y")
    );
  }

  @Test
  void paidCallbackMovesPendingToConfirmed()
  {
    ViewingBooking booking = booking();
    when(viewingBookingRepository.findByReference("VB-123")).thenReturn(Optional.of(booking));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.handlePaymentIntentCallback(intent(PaymentIntentStatus.PAID));

    assertEquals(ViewingBookingStatus.CONFIRMED, booking.getStatus());
    assertEquals(ViewingPaymentStatus.PAID, booking.getPaymentStatus());
    verify(notificationService, never()).createPendingNotification(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void failedCallbackMarksPaymentFailed()
  {
    ViewingBooking booking = booking();
    when(viewingBookingRepository.findByReference("VB-123")).thenReturn(Optional.of(booking));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.handlePaymentIntentCallback(intent(PaymentIntentStatus.EXPIRED));

    assertEquals(ViewingPaymentStatus.FAILED, booking.getPaymentStatus());
  }

  @Test
  void agentApprovalGeneratesPaymentIntentAndNotifiesTenant()
  {
    ViewingBooking booking = booking();
    booking.setStatus(ViewingBookingStatus.DRAFT);
    booking.setRequesterPhoneNumber("+255711111111");
    booking.setPaymentStatus(ViewingPaymentStatus.AWAITING_PAYMENT);
    PaymentIntentDetailsDTO paymentIntent = new PaymentIntentDetailsDTO(
      1L,
      10L,
      TanteService.VIEWING_BOOKING,
      "VB-123",
      BigDecimal.valueOf(5000),
      "TZS",
      "https://api.tante.tz/rent-manager/v1/viewings/payment/callback",
      "https://pay.tante.tz/vb-123",
      PaymentIntentStatus.PENDING,
      LocalDateTime.now(),
      LocalDateTime.now().plusMinutes(30),
      null,
      null
    );
    when(viewingBookingRepository.findById(1L)).thenReturn(Optional.of(booking));
    when(paymentServiceClient.generatePaymentIntent(org.mockito.ArgumentMatchers.any())).thenReturn(ApiResponse.success(paymentIntent, 200));
    when(viewingBookingRepository.save(booking)).thenReturn(booking);

    viewingService.approveBooking(1L);

    assertEquals(ViewingBookingStatus.PENDING, booking.getStatus());
    assertEquals(ViewingPaymentStatus.AWAITING_PAYMENT, booking.getPaymentStatus());
    assertEquals("https://pay.tante.tz/vb-123", booking.getPaymentUrl());
    verify(notificationService).createPendingNotification(org.mockito.ArgumentMatchers.argThat(notification ->
      "+255711111111".equals(notification.recipientPhoneNumber())
        && TanteService.VIEWING_BOOKING.name().equals(notification.title())
        && "VB-123".equals(notification.referenceId())
        && TanteService.VIEWING_BOOKING.name().equals(notification.referenceType())
        && notification.message().contains("https://pay.tante.tz/vb-123")
    ));
  }

  @Test
  void duplicatePaidCallbackIsIdempotent()
  {
    ViewingBooking booking = booking();
    booking.setStatus(ViewingBookingStatus.CONFIRMED);
    booking.setPaymentStatus(ViewingPaymentStatus.PAID);
    when(viewingBookingRepository.findByReference("VB-123")).thenReturn(Optional.of(booking));

    viewingService.handlePaymentIntentCallback(intent(PaymentIntentStatus.PAID));

    assertEquals(ViewingBookingStatus.CONFIRMED, booking.getStatus());
  }

  private ViewingBooking booking()
  {
    ViewingBooking booking = new ViewingBooking();
    booking.setReference("VB-123");
    booking.setStatus(ViewingBookingStatus.PENDING);
    booking.setPaymentStatus(ViewingPaymentStatus.AWAITING_PAYMENT);
    booking.setServiceFee(BigDecimal.valueOf(5000));
    RentalProfile rentalProfile = new RentalProfile();
    rentalProfile.setPhoneNumber("+255700000000");
    booking.setRentalProfile(rentalProfile);
    return booking;
  }

  private PaymentIntentDetailsDTO intent(PaymentIntentStatus status)
  {
    return new PaymentIntentDetailsDTO(
      1L,
      10L,
      TanteService.VIEWING_BOOKING,
      "VB-123",
      BigDecimal.valueOf(5000),
      "TZS",
      "",
      "",
      status,
      null,
      null,
      null,
      LocalDateTime.now()
    );
  }
}
