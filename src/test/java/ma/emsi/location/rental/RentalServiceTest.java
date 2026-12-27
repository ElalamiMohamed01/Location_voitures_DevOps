package ma.emsi.location.rental;

import ma.emsi.location.car.*;
import ma.emsi.location.common.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RentalServiceTest {
    @Mock RentalRepository rentals;
    @Mock CarService cars;
    @InjectMocks RentalService service;
    @Test void createsRentalWhenCarAndDatesAreAvailable() {
        var car = new Car("Dacia", "Logan", "123-A-1", BigDecimal.valueOf(300));
        when(cars.get(1L)).thenReturn(car);
        when(rentals.existsByCarIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(1L, RentalStatus.ACTIVE, LocalDate.parse("2026-10-05"), LocalDate.parse("2026-10-01"))).thenReturn(false);
        when(rentals.save(any(Rental.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var result = service.create(1L, "Ali", LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-05"));
        assertEquals("Ali", result.getCustomerName()); verify(rentals).save(any(Rental.class));
    }
    @Test void rejectsOverlappingRental() {
        when(cars.get(1L)).thenReturn(new Car("Dacia", "Logan", "123-A-1", BigDecimal.TEN));
        when(rentals.existsByCarIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(anyLong(), any(), any(), any())).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.create(1L, "Ali", LocalDate.now(), LocalDate.now().plusDays(1)));
        verify(rentals, never()).save(any());
    }
    @Test void rejectsInvalidDateRange() {
        assertThrows(IllegalArgumentException.class, () -> service.create(1L, "Ali", LocalDate.now().plusDays(2), LocalDate.now()));
    }
    @Test void cancelsExistingRental() {
        var rental = new Rental(new Car("Dacia", "Logan", "123-A-1", BigDecimal.TEN), "Ali", LocalDate.now(), LocalDate.now().plusDays(1));
        when(rentals.findById(7L)).thenReturn(Optional.of(rental));
        assertEquals(RentalStatus.CANCELLED, service.cancel(7L).getStatus());
    }
    @Test void missingCarRaisesNotFound() { when(cars.get(9L)).thenThrow(new NotFoundException("missing")); assertThrows(NotFoundException.class, () -> service.create(9L, "Ali", LocalDate.now(), LocalDate.now())); }
}
