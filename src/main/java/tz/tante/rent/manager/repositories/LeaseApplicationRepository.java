package tz.tante.rent.manager.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tz.tante.rent.manager.enums.LeaseApplicationStatus;
import tz.tante.rent.manager.models.entities.LeaseApplication;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LeaseApplicationRepository extends JpaRepository<LeaseApplication, Long>
{
  List<LeaseApplication> findByRentalProfileIdOrderByCreatedAtDesc(Long rentalProfileId);
  List<LeaseApplication> findByRequesterUserAccountIdOrderByCreatedAtDesc(Long requesterUserAccountId);
  Optional<LeaseApplication> findByReference(String reference);
  boolean existsByUnitIdAndStatusIn(Long unitId, Collection<LeaseApplicationStatus> statuses);
  List<LeaseApplication> findByStatusAndPaymentExpiresAtBefore(
    LeaseApplicationStatus status,
    LocalDateTime expiry
  );
}
