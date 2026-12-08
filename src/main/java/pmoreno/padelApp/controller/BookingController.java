package pmoreno.padelApp.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import jakarta.validation.Valid;
import pmoreno.padelApp.dto.Booking.BookingCheckoutResponse;
import pmoreno.padelApp.dto.Booking.BookingCreateRequest;
import pmoreno.padelApp.dto.Booking.BookingResponse;
import pmoreno.padelApp.service.BookingService;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;



@RestController 
@RequestMapping("/bookings")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService){
        this.bookingService = bookingService;
    }

    @PostMapping()
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<BookingCheckoutResponse> postBooking(Authentication authentication, @Valid @RequestBody BookingCreateRequest bookingRequest) {
        BookingCheckoutResponse checkoutResponse = bookingService.createNewBooking(authentication.getName(), bookingRequest);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{bookingId}")
            .buildAndExpand(checkoutResponse.id())
            .toUri();

        return ResponseEntity.created(location).body(checkoutResponse);
    }

    @GetMapping("/{bookingId}")
    public BookingResponse getBooking(@PathVariable UUID bookingId, Authentication authentication) {
        return bookingService.getBooking(authentication.getName(), bookingId);
    }

    // POST y no DELETE: la reserva no se borra, pasa a cancelada y se reembolsa.
    // 204 = cancelada. Si no se puede, el service lanza la excepción y responde el handler (404, 409 o 502)
    @PostMapping("/{bookingId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> cancelBooking(@PathVariable UUID bookingId, Authentication authentication) {
        bookingService.bookingCancel(authentication.getName(), bookingId);
        return ResponseEntity.noContent().build();
    }
    
    
    
    public String getReservations() {
        return new String("Zero turns available.");
    }

}
