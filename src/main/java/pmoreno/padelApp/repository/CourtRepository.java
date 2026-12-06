package pmoreno.padelApp.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import pmoreno.padelApp.model.Court;

/**
 * CourtRepository
 */
public interface CourtRepository extends JpaRepository<Court, Long> {
    List<Court> findByActiveTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Court> findWithLockById(Long courtId);
}
