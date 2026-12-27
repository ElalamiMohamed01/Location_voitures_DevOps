package ma.emsi.location.rental;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController @RequestMapping("/api/rentals")
public class RentalController {
    private final RentalService service;
    public RentalController(RentalService service) { this.service = service; }
    @GetMapping public List<Rental> list() { return service.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public Rental create(@Valid @RequestBody CreateRental request) {
        return service.create(request.carId(), request.customerName(), request.startDate(), request.endDate());
    }
    @PostMapping("/{id}/cancel") public Rental cancel(@PathVariable long id) { return service.cancel(id); }
    public record CreateRental(@NotNull Long carId, @NotBlank String customerName, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}
}
