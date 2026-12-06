package pmoreno.padelApp.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import pmoreno.padelApp.model.Tournament;
import pmoreno.padelApp.model.TournamentState;

/**
 * TournamentRepository
 */
public interface TournamentRepository extends JpaRepository<Tournament, Long> {

    Optional<Tournament> findByPublicId(UUID publicId);

    // Solo para inscribirse: bloquea el torneo hasta que termine la transacción, para que nadie más coja plaza a la vez
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Tournament> findWithLockByPublicId(UUID publicId);

    Optional<Tournament> findByPublicIdAndState(UUID publicId, TournamentState tournamentState);

    // Listados ordenados por fecha de comienzo: primero los más próximos
    List<Tournament> findAllByOrderByStartDateAsc();

    List<Tournament> findByStateOrderByStartDateAsc(TournamentState tournamentState);
}