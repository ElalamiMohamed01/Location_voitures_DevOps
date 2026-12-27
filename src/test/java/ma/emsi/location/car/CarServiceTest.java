package ma.emsi.location.car;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarServiceTest {
    @Mock CarRepository cars;
    @InjectMocks CarService service;
    @Test void createsCarWithUniqueRegistration() {
        var car = new Car("Dacia", "Logan", "123-A-1", BigDecimal.valueOf(300));
        when(cars.findByRegistrationIgnoreCase("123-A-1")).thenReturn(Optional.empty());
        when(cars.save(car)).thenReturn(car);
        assertSame(car, service.create(car));
    }
    @Test void rejectsDuplicateRegistration() {
        when(cars.findByRegistrationIgnoreCase("123-A-1")).thenReturn(Optional.of(new Car("Dacia", "Sandero", "123-A-1", BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class, () -> service.create(new Car("Dacia", "Logan", "123-A-1", BigDecimal.TEN)));
    }
}
