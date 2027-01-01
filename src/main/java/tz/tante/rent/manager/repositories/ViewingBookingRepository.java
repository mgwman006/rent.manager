package tz.tante.rent.manager.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import tz.tante.rent.manager.enums.ViewingBookingStatus;
import tz.tante.rent.manager.enums.ViewingOutcomeType;
import tz.tante.rent.manager.enums.ViewingPaymentStatus;
import tz.tante.rent.manager.models.entities.ViewingBooking;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ViewingBookingRepository extends JpaRepository<ViewingBooking, Long> {
  List<ViewingBooking> findByRentalProfileId(Long rentalProfileId);

  List<ViewingBooking> findByRequesterUserAccountId(Long requesterUserAccountId);

  List<ViewingBooking> findByStatus(ViewingBookingStatus status);

  List<ViewingBooking> findByRentalProfileIdAndStatusNotIn(Long rentalProfileId, Collection<ViewingBookingStatus> excludedStatuses);

  List<ViewingBooking> findByStatusAndHoldExpiresAtBefore(ViewingBookingStatus status, LocalDateTime cutoff);

  Optional<ViewingBooking> findByReference(String reference);

  @Query("select b.id from ViewingBooking b join b.outcome o "
    + "where b.status = :status and o.type = :outcome and b.id > :afterId order by b.id")
  List<Long> findSettlementCandidateIds(@Param("status") ViewingBookingStatus status,
    @Param("outcome") ViewingOutcomeType outcome, @Param("afterId") Long afterId, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select b from ViewingBooking b where b.id = :id")
  Optional<ViewingBooking> findByIdForSettlement(@Param("id") Long id);

  List<ViewingBooking> findByPaymentStatus(ViewingPaymentStatus viewingPaymentStatus);
}
