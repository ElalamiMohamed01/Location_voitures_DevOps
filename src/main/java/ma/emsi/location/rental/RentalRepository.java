package ma.emsi.location.rental;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;

public interface RentalRepository extends JpaRepository<Rental, Long> {
    boolean existsByCarIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(Long carId, RentalStatus status, LocalDate end, LocalDate start);
}
