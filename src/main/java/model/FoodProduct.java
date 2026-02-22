package model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class FoodProduct extends Product {
    private LocalDate expDate;

    public FoodProduct(String id, String name, BigDecimal basePrice, int quantity, LocalDate expDate) {
        super(id, name, basePrice, quantity);
        if (expDate == null) {
            throw new IllegalArgumentException("Дата срока годности обязательна для продуктов");
        }
        this.setCategory(Category.FOOD);
        this.expDate = expDate;
    }

    @JsonIgnore
    @Override
    public boolean isExpired() {
        return LocalDate.now().isAfter(expDate);
    }
    @Override
    public BigDecimal calculateFinalPrice() {
        if(isExpired()) {
            return BigDecimal.ZERO;
        }
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), expDate);
        BigDecimal price = getBasePrice();
        if(daysLeft <= 2) {
            return price.multiply(new BigDecimal("0.5")).setScale(2, RoundingMode.HALF_UP);
        }
        return price;
    }
    @Override
    public String toCsvString() {
        // Пишем метку типа "FOOD", потом вызываем общие поля через super, потом дату
        return "FOOD;" + super.toCsvString() + ";" + expDate;
    }
}

