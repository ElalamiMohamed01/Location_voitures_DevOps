package ma.emsi.location.car;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@Entity
@Table(name = "cars", uniqueConstraints = @UniqueConstraint(name = "uk_car_registration", columnNames = "registration"))
public class Car {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Size(max = 80) private String brand;
    @NotBlank @Size(max = 100) private String model;
    @NotBlank @Size(max = 20) private String registration;
    @NotNull @DecimalMin("0.01") @Column(precision = 10, scale = 2) private BigDecimal dailyRate;
    private boolean available = true;

    protected Car() {}
    public Car(String brand, String model, String registration, BigDecimal dailyRate) {
        this.brand = brand; this.model = model; this.registration = registration; this.dailyRate = dailyRate; this.available = true;
    }
    public Long getId() { return id; }
    public String getBrand() { return brand; }
    public String getModel() { return model; }
    public String getRegistration() { return registration; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public boolean isAvailable() { return available; }
    public void setBrand(String brand) { this.brand = brand; }
    public void setModel(String model) { this.model = model; }
    public void setRegistration(String registration) { this.registration = registration; }
    public void setDailyRate(BigDecimal dailyRate) { this.dailyRate = dailyRate; }
    public void setAvailable(boolean available) { this.available = available; }
}
