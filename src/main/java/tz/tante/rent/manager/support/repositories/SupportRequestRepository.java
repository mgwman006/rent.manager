package tz.tante.rent.manager.support.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tz.tante.rent.manager.support.models.entities.SupportRequest;

import java.util.List;

@Repository
public interface SupportRequestRepository extends JpaRepository<SupportRequest, Long>
{
  List<SupportRequest> findAllByOrderByCreatedAtDesc();
}
