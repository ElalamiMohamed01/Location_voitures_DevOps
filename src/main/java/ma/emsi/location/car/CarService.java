package ma.emsi.location.car;

import ma.emsi.location.common.NotFoundException;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CarService {
    private final CarRepository cars;
    public CarService(CarRepository cars) { this.cars = cars; }
    public List<Car> list() { return cars.findAll(); }
    public Car get(long id) { return cars.findById(id).orElseThrow(() -> new NotFoundException("Voiture introuvable: " + id)); }
    public Car create(Car car) {
        if (cars.findByRegistrationIgnoreCase(car.getRegistration()).isPresent()) throw new IllegalArgumentException("Cette immatriculation existe déjà");
        return cars.save(car);
    }
    public void delete(long id) { cars.delete(get(id)); }
}
