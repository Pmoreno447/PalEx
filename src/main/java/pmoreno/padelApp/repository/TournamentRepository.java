package pmoreno.padelApp.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import pmoreno.padelApp.model.Tournament;
import pmoreno.padelApp.model.TournamentState;

/**
 * TournamentRepository
 */
public interface TournamentRepository extends JpaRepository<Tournament, Long> {

    Optional<Tournament> findByPublicId(UUID publicId);

    // Los métodos WithLock bloquean el torneo hasta que termina la transacción. Son para todo lo que cambia
    // sus plazas o su estado: inscribirse, cancelar, vencer y dar de baja (ADR-010). Para consultar, los normales
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Tournament> findWithLockByPublicId(UUID publicId);

    // El torneo de una inscripción. La subconsulta saca solo su id: si se cargara antes el torneo o la inscripción,
    // Hibernate devolvería después del bloqueo los datos antiguos que ya tenía en memoria
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select t from Tournament t
        where t.id = (select r.tournament.id from TournamentRegistration r where r.publicId = :inscriptionId)
    """)
    Optional<Tournament> findWithLockByInscription(UUID inscriptionId);

    Optional<Tournament> findByPublicIdAndState(UUID publicId, TournamentState tournamentState);

    // Listados ordenados por fecha de comienzo: primero los más próximos
    List<Tournament> findAllByOrderByStartDateAsc();

    List<Tournament> findByStateOrderByStartDateAsc(TournamentState tournamentState);
}