package pmoreno.padelApp.service;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pmoreno.padelApp.dto.Tournament.TournamentCreateRequest;
import pmoreno.padelApp.dto.Tournament.TournamentListResponse;
import pmoreno.padelApp.dto.Tournament.TournamentResponse;
import pmoreno.padelApp.exceptions.BadRequestException;
import pmoreno.padelApp.exceptions.ConflictException;
import pmoreno.padelApp.exceptions.ResourceNotFoundException;
import pmoreno.padelApp.model.BookingState;
import pmoreno.padelApp.model.Court;
import pmoreno.padelApp.model.Tournament;
import pmoreno.padelApp.model.TournamentRegistration;
import pmoreno.padelApp.model.TournamentState;
import pmoreno.padelApp.repository.BookingRepository;
import pmoreno.padelApp.repository.CourtRepository;
import pmoreno.padelApp.repository.TournamentInscriptionRepository;
import pmoreno.padelApp.repository.TournamentRepository;

@Service 
public class TournamentService {
    private final TournamentRepository tournamentRepository;
    private final CourtRepository courtRepository;
    private final BookingRepository bookingRepository;
    private final TournamentInscriptionRepository tournamentInscriptionRepository;
    private final StripeService stripeService;

    public TournamentService(TournamentRepository tournamentRepository,
                                CourtRepository courtRepository,
                                BookingRepository bookingRepository,
                                TournamentInscriptionRepository tournamentInscriptionRepository,
                                StripeService stripeService){
        this.tournamentRepository = tournamentRepository;
        this.courtRepository = courtRepository;
        this.bookingRepository = bookingRepository;
        this.tournamentInscriptionRepository = tournamentInscriptionRepository;
        this.stripeService = stripeService;
    }

    @Transactional 
    public TournamentResponse createTournament(TournamentCreateRequest tournamentCreateRequest){
        // Comprueba si la fecha de fin es posterior a la de inicio
        if (!tournamentCreateRequest.endDate().isAfter(tournamentCreateRequest.startDate())) {
            throw new BadRequestException("La fecha de fin tiene que ser posterior a la de comienzo");
        }

        // Comprueba si las pistas existen
        List<Court> courts = courtRepository.findAllById(tournamentCreateRequest.courtIds());
        if (courts.size() != tournamentCreateRequest.courtIds().size()) {
            throw new ResourceNotFoundException("Alguna de las pistas indicadas no existe");
        }

        // Comprobamos si esta disponible el espacio de tiempo seleccionado:
        for(Long courtId :tournamentCreateRequest.courtIds()){
            boolean existBooking = bookingRepository.existsOverlapping(courtId, tournamentCreateRequest.startDate(), tournamentCreateRequest.endDate(), EnumSet.of(BookingState.PENDING, BookingState.COMPLETED));

            if(existBooking){
                throw new ConflictException("Error al crear torneo. El plazo ya contiene reservas");
            }
        }

        Tournament t = new Tournament(tournamentCreateRequest.name(), 
                                        tournamentCreateRequest.description(),
                                        tournamentCreateRequest.startDate(), 
                                        tournamentCreateRequest.endDate(), 
                                        tournamentCreateRequest.entryPrice(),
                                        tournamentCreateRequest.maxSlots(), 
                                        new HashSet<>(courts));
                                        
        Tournament saved = tournamentRepository.save(t);
        return TournamentResponse.from(saved);
    }

    @Transactional (readOnly = true)
    public TournamentResponse getTournament(UUID publicId, boolean isAdmin){
        // El admin ve cualquier torneo; el resto solo los abiertos. Si no lo puede ver, 404 como si no existiera (ADR-006)
        Tournament tournament = (isAdmin
                ? tournamentRepository.findByPublicId(publicId)
                : tournamentRepository.findByPublicIdAndState(publicId, TournamentState.OPEN))
            .orElseThrow(() -> new ResourceNotFoundException("Torneo no encontrado"));
        return TournamentResponse.from(tournament);
    }

    // Misma regla que al consultar uno: el admin ve todos, el resto solo los abiertos
    @Transactional (readOnly = true)
    public List<TournamentListResponse> getTournaments(boolean isAdmin){
        List<Tournament> tournaments = isAdmin
            ? tournamentRepository.findAllByOrderByStartDateAsc()
            : tournamentRepository.findByStateOrderByStartDateAsc(TournamentState.OPEN);

        return tournaments.stream()
            .map(TournamentListResponse::from)
            .toList();
    }

    // Baja lógica (HU-17): el torneo queda CANCELLED, no se borra, para conservar el historial de inscripciones y reembolsos.
    // Si un reembolso falla a mitad, la BD se deshace pero Stripe ya ha devuelto los anteriores: reintentar es seguro,
    // porque tournamentRefund no repite una devolución hecha y expireSession ignora las sesiones ya cerradas
    @Transactional
    public void cancelTournament(UUID publicId){
        // Bloqueado durante toda la baja: nadie se inscribe ni cancela mientras se recorren las inscripciones (ADR-010)
        Tournament tournament = tournamentRepository.findWithLockByPublicId(publicId)
            .orElseThrow(() -> new ResourceNotFoundException("Torneo no encontrado"));

        if(tournament.getState() == TournamentState.CANCELLED || tournament.getState() == TournamentState.FINISHED){
            throw new ConflictException("El torneo " + tournament.getName() + " no se puede cancelar en su estado actual");
        }

        for(TournamentRegistration registration : tournamentInscriptionRepository.findByTournament(tournament)){
            if(registration.getState() == BookingState.COMPLETED){
                // Pagada: se devuelve el importe
                stripeService.tournamentRefund(registration);
                registration.setState(BookingState.CANCELLED);
            }
            else if(registration.getState() == BookingState.PENDING){
                // Sin pagar: no hay nada que devolver, pero se cierra la sesión para que nadie pague un torneo cancelado
                if(registration.getStripeSessionId() != null){
                    stripeService.expireSession(registration.getStripeSessionId());
                }
                registration.setState(BookingState.CANCELLED);
            }
            // EXPIRED o CANCELLED: ya no ocupan plaza ni tienen dinero pendiente
        }

        tournament.setState(TournamentState.CANCELLED);
    }
}
