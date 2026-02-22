package database;

import model.Category;
import model.FoodProduct;
import model.Product;
import model.TechnoProduct;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ProductRepository {

    public void save(Product product) {
        // Добавили новые колонки в SQL запрос
        String sql = "INSERT INTO products (id, name, price, quantity, category_id, product_type, " +
                "expiration_date, warranty_months, is_fragile) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            // Общие поля
            pstmt.setString(1, product.getId());
            pstmt.setString(2, product.getName());
            pstmt.setBigDecimal(3, product.getBasePrice());
            pstmt.setInt(4, product.getQuantity());

            int catId = (product.getCategory() == Category.FOOD) ? 1 : 2;
            pstmt.setInt(5, catId);

            // Специфические поля
            if (product instanceof FoodProduct food) {
                pstmt.setString(6, "FOOD");
                pstmt.setDate(7, java.sql.Date.valueOf(food.getExpDate())); // Конвертируем LocalDate в sql.Date
                pstmt.setNull(8, java.sql.Types.INTEGER); // У еды нет гарантии
                pstmt.setNull(9, java.sql.Types.BOOLEAN); // Еда обычно не "хрупкая" в нашей логике
            } else if (product instanceof TechnoProduct techno) {
                pstmt.setString(6, "TECHNO");
                pstmt.setNull(7, java.sql.Types.DATE); // У техники нет срока годности
                pstmt.setInt(8, techno.getWarrantyMonths());
                pstmt.setBoolean(9, techno.isFragile());
            }

            pstmt.executeUpdate();
            System.out.println("Продукт сохранен со всеми деталями!");

        } catch (SQLException e) {
            System.err.println("Ошибка сохранения: " + e.getMessage());
        }
    }
    public List<Product> findAll() {
        List<Product> result = new ArrayList<>();
        String sql = "SELECT p.*, c.name as category_name FROM products p " +
                "JOIN categories c ON p.category_id = c.id";

        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                String type = rs.getString("product_type");
                Product product;

                // Магия: решаем, какой объект создать на основе данных из БД
                if ("FOOD".equals(type)) {
                    product = new FoodProduct(
                            rs.getString("id"),
                            rs.getString("name"),
                            rs.getBigDecimal("price"),
                            rs.getInt("quantity"),
                            rs.getDate("expiration_date").toLocalDate()
                    );
                } else {
                    product = new TechnoProduct(
                            rs.getString("id"),
                            rs.getString("name"),
                            rs.getBigDecimal("price"),
                            rs.getInt("quantity"),
                            rs.getInt("warranty_months"),
                            rs.getBoolean("is_fragile")
                    );
                }
                result.add(product);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }
    public void delete(String id) {
        String sql = "DELETE FROM products WHERE id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, id);
            int affectedRows = pstmt.executeUpdate();

            if (affectedRows > 0) {
                System.out.println("Продукт с ID " + id + " удален из базы данных.");
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при удалении из БД: " + e.getMessage());
        }
    }
    public void updateQuantity(String id, int newQuantity) {
        String sql = "UPDATE products SET quantity = ? WHERE id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, newQuantity);
            pstmt.setString(2, id);

            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Ошибка обновления количества: " + e.getMessage());
        }
    }

}