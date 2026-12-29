package ma.emsi.location;

import ma.emsi.location.car.Car;
import ma.emsi.location.car.CarRepository;
import ma.emsi.location.rental.Rental;
import ma.emsi.location.rental.RentalRepository;
import ma.emsi.location.rental.RentalStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class PersistenceIntegrationTest {
    @Autowired
    private CarRepository cars;

    @Autowired
    private RentalRepository rentals;

    @Test
    void flywaySchemaSupportsEntitiesAndRepositoryQueries() {
        var car = cars.saveAndFlush(new Car("Dacia", "Logan", "123-A-1", BigDecimal.valueOf(300)));
        var start = LocalDate.of(2026, 10, 1);
        var end = LocalDate.of(2026, 10, 5);
        rentals.saveAndFlush(new Rental(car, "Ali", start, end));

        assertTrue(cars.findByRegistrationIgnoreCase("123-A-1").isPresent());
        assertTrue(rentals.existsByCarIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            car.getId(), RentalStatus.ACTIVE, end, start));
    }
}
