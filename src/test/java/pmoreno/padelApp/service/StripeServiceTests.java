package pmoreno.padelApp.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.stripe.StripeClient;

import pmoreno.padelApp.exceptions.PaymentGatewayException;
import pmoreno.padelApp.model.Booking;
import pmoreno.padelApp.model.BookingState;

// Solo los casos en los que no hay que llegar a llamar a Stripe
@ExtendWith(MockitoExtension.class)
public class StripeServiceTests {
    @Mock
    private StripeClient stripeClient;

    private StripeService stripeService;

    @BeforeEach
    void setUp(){
        stripeService = new StripeService(stripeClient, "http://localhost:5173", 30);
    }

    // Reserva pagada sin paymentIntentId
    private Booking paidBooking(String amount){
        LocalDateTime start = LocalDateTime.now().plusDays(3);
        return new Booking(start, start.plusMinutes(90), new BigDecimal(amount), BookingState.COMPLETED, null, null);
    }

    @Test
    @DisplayName("Should not call Stripe when there was nothing to pay")
    void shouldSkipRefund_whenAmountIsZero(){
        stripeService.bookingRefund(paidBooking("0.00"));

        verifyNoInteractions(stripeClient);
    }

    @Test
    @DisplayName("Should fail instead of searching refunds without a payment reference")
    void shouldFailRefund_whenPaymentIntentIsMissing(){
        assertThrows(PaymentGatewayException.class, () -> stripeService.bookingRefund(paidBooking("12.00")));

        verifyNoInteractions(stripeClient);
    }
}
