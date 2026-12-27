package ma.emsi.location.rental;

import ma.emsi.location.car.CarService;
import ma.emsi.location.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

@Service
public class RentalService {
    private final RentalRepository rentals;
    private final CarService cars;
    public RentalService(RentalRepository rentals, CarService cars) { this.rentals = rentals; this.cars = cars; }
    public List<Rental> list() { return rentals.findAll(); }
    @Transactional
    public Rental create(long carId, String customer, LocalDate start, LocalDate end) {
        if (end.isBefore(start)) throw new IllegalArgumentException("La date de fin doit être après la date de début");
        CarCheck.requireCustomer(customer);
        var car = cars.get(carId);
        if (rentals.existsByCarIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(carId, RentalStatus.ACTIVE, end, start))
            throw new IllegalArgumentException("Cette voiture est déjà réservée sur cette période");
        return rentals.save(new Rental(car, customer.trim(), start, end));
    }
    @Transactional
    public Rental cancel(long id) {
        var rental = rentals.findById(id).orElseThrow(() -> new NotFoundException("Réservation introuvable: " + id));
        if (rental.getStatus() == RentalStatus.CANCELLED) throw new IllegalArgumentException("La réservation est déjà annulée");
        rental.cancel(); return rental;
    }
    private static final class CarCheck {
        static void requireCustomer(String customer) { if (customer == null || customer.isBlank()) throw new IllegalArgumentException("Le nom du client est obligatoire"); }
    }
}
