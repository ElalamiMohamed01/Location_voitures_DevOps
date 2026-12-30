package ma.emsi.location.car;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.List;

@RestController @RequestMapping("/api/cars")
public class CarController {
    private final CarService service;
    public CarController(CarService service) { this.service = service; }
    @GetMapping public List<Car> list() { return service.list(); }
    @GetMapping("/{id}") public Car get(@PathVariable long id) { return service.get(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Car create(@Valid @RequestBody CreateCar request) {
        return service.create(new Car(request.brand(), request.model(), request.registration(), request.dailyRate()));
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id) { service.delete(id); }

    public record CreateCar(
        @NotBlank @Size(max = 80) String brand,
        @NotBlank @Size(max = 100) String model,
        @NotBlank @Size(max = 20) String registration,
        @NotNull @DecimalMin("0.01") BigDecimal dailyRate
    ) {}
}
