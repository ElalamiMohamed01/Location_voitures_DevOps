package ma.emsi.location.rental;

import ma.emsi.location.car.Car;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

@Entity
@Table(name = "rentals", indexes = @Index(name = "idx_rental_car_dates", columnList = "car_id,start_date,end_date"))
public class Rental {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "car_id", nullable = false) private Car car;
    @NotBlank @Size(max = 120) private String customerName;
    @NotNull @Column(name = "start_date") private LocalDate startDate;
    @NotNull @Column(name = "end_date") private LocalDate endDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private RentalStatus status = RentalStatus.ACTIVE;

    protected Rental() {}
    public Rental(Car car, String customerName, LocalDate startDate, LocalDate endDate) {
        this.car = car; this.customerName = customerName; this.startDate = startDate; this.endDate = endDate; this.status = RentalStatus.ACTIVE;
    }
    public Long getId() { return id; }
    public Car getCar() { return car; }
    public String getCustomerName() { return customerName; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public RentalStatus getStatus() { return status; }
    public void cancel() { this.status = RentalStatus.CANCELLED; }
}
