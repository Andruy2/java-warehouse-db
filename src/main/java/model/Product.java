package model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;

import java.math.BigDecimal;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "category", // Проверь, нет ли тут опечатки
        visible = true     // Добавь это, чтобы Jackson видел поле при десериализации
)
@JsonSubTypes({
        @JsonSubTypes.Type(value = FoodProduct.class, name = "FOOD"),
        @JsonSubTypes.Type(value = TechnoProduct.class, name = "TECHNICS")
})

@Setter
@Getter
@RequiredArgsConstructor
@NoArgsConstructor
public abstract class Product {
    @NonNull
    private String id;
    @NonNull
    private String name;
    @NonNull
    private BigDecimal basePrice;
    @NonNull
    private int quantity;
    private Category category;

    public abstract BigDecimal calculateFinalPrice();

    @JsonIgnore
    public boolean isExpired() {
        return false;
    }

    public void addQuantity(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Добавляемое количество не может быть отрицательным");
        }
        this.quantity += amount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true; // Сначала проверяем, не один ли это объект в памяти
        if (o == null || getClass() != o.getClass()) return false; // Проверка на null и тип класса
        Product product = (Product) o;
        return Objects.equals(id, product.id); // Основная логика: равенство по ID
    }

    public String toCsvString() {
        // Собираем общие данные: ID, Имя, Цена, Кол-во
        return String.join(";", id, name, basePrice.toString(), String.valueOf(quantity));
    }
    @Override
    public int hashCode() {
        return Objects.hash(id); // Хэш генерируется только на основе ID
    }
}
