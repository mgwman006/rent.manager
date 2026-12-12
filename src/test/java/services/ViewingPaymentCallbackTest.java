package services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.enums.PaymentIntentStatus;
import tz.tante.rent.manager.enums.TanteService;
import tz.tante.rent.manager.enums.ViewingBookingStatus;
import tz.tante.rent.manager.enums.ViewingPaymentStatus;
import tz.tante.rent.manager.messaging.notification.NotificationService;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.models.entities.ViewingBooking;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.repositories.ViewingBookingRepository;
import tz.tante.rent.manager.repositories.ViewingOutcomeRepository;
import tz.tante.rent.manager.services.ViewingRefundNotifier;
import tz.tante.rent.manager.services.ViewingService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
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
      "https://api.tante.tz/rent-manager"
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
