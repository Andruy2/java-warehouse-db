package service;
import database.ProductRepository;
import lombok.Getter;
import model.Product;
import model.Category;
import model.FoodProduct;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.core.type.TypeReference;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Getter
public class Warehouse {
    private Map<Category, Map<String, Product>> inventory = new HashMap<>();
    private static final String FILE_NAME = "inventory.json";
    private final ProductRepository productRepository = new ProductRepository();
    public Warehouse() {
        // При создании склада сразу идем в базу
        List<Product> fromDb = productRepository.findAll();

        // Превращаем список из базы в Map (чтобы поиск по ID работал мгновенно)
        this.inventory = fromDb.stream()
                .collect(Collectors.groupingBy(Product::getCategory, Collectors.toMap(Product::getId, p->p)));
    }

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule()) // Чтобы работал с LocalDate
            .enable(SerializationFeature.INDENT_OUTPUT);

    private synchronized void saveToFile() {
        try {
            mapper.writeValue(new File(FILE_NAME), inventory);
        } catch (IOException e) {
            System.err.println("Ошибка автосохранения: " + e.getMessage());
        }
    }

    // Метод загрузки вызывается один раз при старте программы
    public synchronized void loadFromFile() {
        File file = new File(FILE_NAME);
        if (!file.exists()) return;

        try {
            Map<Category, Map<String, Product>> loadedData = mapper.readValue(
                    file,
                    new TypeReference<Map<Category, Map<String, Product>>>() {}
            );
            inventory.clear();
            inventory.putAll(loadedData);
        } catch (IOException e) {
            System.err.println("Не удалось загрузить данные: " + e.getMessage());
        }
    }

    public void addProduct(Product product) {
        if (product.getBasePrice() == null) {
            throw new IllegalArgumentException("Цена продукта не может быть null!");
        }
        if (product.getBasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Цена не может быть отрицательной: " + product.getBasePrice());
        }
        Map<String, Product> categoryMap = inventory.computeIfAbsent(product.getCategory(), k -> new HashMap<>());
        categoryMap.merge(product.getId(), product, (oldValue, newValue) -> {
            oldValue.addQuantity(newValue.getQuantity());
            return oldValue;
        });
        saveToFile();
        productRepository.save(product);
    }


    public BigDecimal calculateTotalPrice() {
        return inventory.values().stream() // Получаем Stream<Map<String, Product>>
                // Вскрываем внутренние мапы (вытряхиваем продукты на ленту)
                .flatMap(catMap -> catMap.values().stream()) // Теперь Stream<Product>

                // Превращаем каждый продукт в его стоимость (BigDecimal)
                // Здесь МАР идеален, так как мы берем объект и получаем из него значение
                .map(p -> p.calculateFinalPrice().multiply(BigDecimal.valueOf(p.getQuantity()))) // Теперь Stream<BigDecimal>

                // Схлопываем все цены в одну общую сумму
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<Product> getExpiredProducts() {
        return inventory.values().stream()
                .flatMap(catMap -> catMap.values().stream())
                .filter(Product::isExpired)
                .toList();
    }

    public void printReport(List<Product> expiredList) {
        System.out.println("--- ОТЧЕТ ПО ПРОСРОЧКЕ ---");

        if (expiredList.isEmpty()) {
            System.out.println("Просроченных товаров нет.");
            return;
        }

        expiredList.stream()
                .map(p -> "  - " + p.getName() + " (Кол-во: " + p.getQuantity() + ")" +
                        (p instanceof FoodProduct food ? " [Срок: " + food.getExpDate() + "]" : ""))
                .forEach(System.out::println);
    }

    public void printAll() {
        inventory.forEach((category, productMap) -> {
            System.out.println("\n[ КАТЕГОРИЯ: " + category + " ]");

            if (productMap.values().stream()
                    .anyMatch(p -> p instanceof FoodProduct)) {
                System.out.println("  --- Актуальные товары ---");
                productMap.values().stream().filter(p -> !p.isExpired()).forEach(p -> System.out.println("  " + p.getName()));

                System.out.println("  --- Просроченные товары ---");
                productMap.values().stream().filter(Product::isExpired).forEach(p -> System.out.println("  [ПРОСРОЧЕНО] " + p.getName()));
            } else {
                // Для электроники и прочего просто выводим всё подряд
                productMap.values().forEach(p -> System.out.println("  " + p.getName()));
            }
        });
    }

    public Optional<Product> findProductById(String id) {
        return inventory.values().stream()           // 1. Получаем поток всех внутренних мап (значения внешней мапы)
                .flatMap(catMap -> catMap.values().stream()) // 2. "Разглаживаем" их: превращаем поток мап в поток самих Продуктов
                .filter(p -> p.getId().equals(id))       // 3. Оставляем только тот продукт, чей ID совпал
                .findFirst();                             // 4. Забираем первый найденный (возвращает Optional)
    }
    public void clearExpired(List<Product> expiredList) {

        inventory.values().forEach(catMap ->
                catMap.values().removeIf(expiredList::contains)
        );

        System.out.println("Склад очищен от просрочки!");
    }
    public void removeProduct(String id, Category category) {
        // 1. Удаляем из оперативной памяти (из мапы)
        if (inventory.containsKey(category)) {
            inventory.get(category).remove(id);
        }
        productRepository.delete(id);
    }

    public void sellProduct(String id, Category category, int count) {
        Product product = inventory.get(category).get(id);
        if (product != null && product.getQuantity() >= count) {
            // Уменьшаем в Java
            product.setQuantity(product.getQuantity() - count);
            if (product.getQuantity() == 0) {
                removeProduct(id, category);
            } else {
                productRepository.updateQuantity(id, product.getQuantity());
            }
        }
    }
    /*  public void testConnection() {
        String sql = "SELECT name FROM categories";

        try (Connection conn = DatabaseConfig.getConnection();
             var statement = conn.createStatement();
             var resultSet = statement.executeQuery(sql)) {

            System.out.println("Категории из базы:");
            while (resultSet.next()) {
                System.out.println("- " + resultSet.getString("name"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
     */
}
