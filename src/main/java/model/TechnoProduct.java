package model;

import com.fasterxml.jackson.annotation.JsonTypeName;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
@Getter
@Setter
@ToString(callSuper = true)
@NoArgsConstructor
public class TechnoProduct extends Product {
    private int warrantyMonths;
    private boolean isFragile;

    public TechnoProduct(String id, String name, BigDecimal basePrice, int quantity, int warrantyMonths, boolean isFragile) {
        super(id, name, basePrice, quantity);
        if (warrantyMonths <= 0) {
            throw new IllegalArgumentException("Гарантийный срок не может быть отрицательным или нулевым");
        }
        this.setCategory(Category.TECHNICS);
        this.warrantyMonths = warrantyMonths;
        this.isFragile = isFragile;
    }

    @Override
    public BigDecimal calculateFinalPrice() {
        BigDecimal price = getBasePrice();
        if (isFragile) {
            return price.multiply(new BigDecimal("1.05")).setScale(2, RoundingMode.HALF_UP);
        }
        return price;
    }
}


