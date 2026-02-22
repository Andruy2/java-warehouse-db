import model.FoodProduct;
import model.Product;
import model.TechnoProduct;
import service.Warehouse;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Scanner;
import java.util.Set;
import java.util.function.Function;


public class Main {
    private static <T> T readSafe(String message, Scanner scanner, Function<String, T> converter) {
        while (true) {
            // Очищаем буфер перед выводом нового сообщения
            System.out.flush();
            System.out.print(message + "(0 для выхода): ");

            String input = scanner.nextLine().trim();

            if ("0".equals(input)) throw new ExitToMenuException();
            if (input.isEmpty()) continue;

            try {
                return converter.apply(input);
            } catch (Exception e) {
                // Печатаем ошибку в обычный поток вывода
                System.out.println(">>> Ошибка: " + e.getMessage());

                // Принудительно ждем 10-50 мс, чтобы консоль успела "прожевать" вывод
                try {
                    Thread.sleep(50);
                } catch (InterruptedException ignored) {}

                // Снова чистим поток
                System.out.flush();
            }
        }
    }

    private static String askFileName(Scanner scanner, boolean mustExist) {
        return readSafe("Введите имя файла (0 для отмена)", scanner, s -> {
            if (s.equals("0")) throw new ExitToMenuException();
            if (mustExist && !Files.exists(Paths.get(s))) {
                throw new IllegalArgumentException("Файл не найден!");
            }
            return s;
        });
    }

    private static void addProductFlow(Warehouse warehouse, Scanner scanner) {
            String category = readSafe("Категория", scanner, s -> {
                if(!Set.of("0", "1", "2").contains(s)) throw new IllegalArgumentException();
                return s;
            });
            // 1. Просто текст
            String id = readSafe("Айди", scanner, s -> {
                if(warehouse.findProductById(s).isPresent()) throw new IllegalArgumentException("Такой товар уже есть!");
                return s;
            });
            String name = readSafe("Название", scanner, s -> s);

            // 2. BigDecimal с нашим replace
            BigDecimal price = readSafe("Цена", scanner, s -> {
                BigDecimal val = new BigDecimal(s.replace(',', '.'));
                if (val.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException();
                return val;
            });

            // 3. Целое число
            int qty = readSafe("Количество", scanner, s-> {
                int q = Integer.parseInt(s);
                if (q <= 0) throw new IllegalArgumentException();
                return q;
            });

            Product p = switch(category) {
                case("1") -> {
                    LocalDate date = readSafe("Срок годности (гггг-мм-дд)", scanner, s-> {
                        LocalDate d = LocalDate.parse(s);
                        if (d.isBefore(LocalDate.now())) {
                            // А здесь мы добавляем свою проверку на логику
                            throw new IllegalArgumentException("Дата уже прошла! Товар просрочен.");
                        }
                        return d;
                    });
                    yield new FoodProduct(id, name, price, qty, date);
                }
                case("2") -> {
                    int warrantyMonths = readSafe("Длительность гарантии(месяцев)", scanner, s -> {
                        int months = Integer.parseInt(s);
                        if (months <= 0) throw new IllegalArgumentException();
                        return months;
                    });
                    boolean isFragile = readSafe("Хрупкий ли товар(1-да, 2-нет)", scanner, s ->{
                        if (s.equals("1")) return true;
                        if (s.equals("2")) return false;
                        throw new IllegalArgumentException();
                    });
                    yield new TechnoProduct(id, name, price, qty, warrantyMonths, isFragile);
                }

                default -> throw new ExitToMenuException();
            };
            warehouse.addProduct(p);
            System.out.println("Товар добавлен!");
    }

    public static void main(String[] args) {
        Warehouse warehouse = new Warehouse();
        Scanner scanner = new Scanner(System.in);

        boolean isRunning = true;

        while (isRunning) {
            try {
                System.out.println("\n--- МЕНЮ СКЛАДА ---");
                System.out.println("1. Добавить товар");
                System.out.println("2. Показать отчет по просрочке");
                System.out.println("3. Показать все товары");
                System.out.println("4. Посчитать общую цену всех товаров на складе");
                System.out.println("5. Удалить просрочку со склада");
                System.out.println("6. Выгрузить данные из файла");
                System.out.println("7. Удалить товар со склада");
                System.out.println("8. Продать товар");
                System.out.println("0. Выход");
                System.out.print("Выберите действие: ");

                String choice = scanner.nextLine();
                switch (choice) {
                    case "1" -> addProductFlow(warehouse, scanner);
                    case "2" -> warehouse.printReport(warehouse.getExpiredProducts());
                    case "3" -> {
                        if (warehouse.getInventory().isEmpty()) {
                            System.out.println("Склад пока пуст.");
                        } else {
                            warehouse.printAll();
                        }
                    }
                    case "4" ->
                            System.out.println("Общая цена всех товаров на складе: " + warehouse.calculateTotalPrice() + " руб.");
                    case "5" -> {
                        warehouse.clearExpired(warehouse.getExpiredProducts());
                        System.out.println("Просрочка удалена успешно!");
                    }
                    case "6" -> {
                        new Thread(() -> {
                            try {
                                warehouse.loadFromFile();
                                // Метод loadFromFile должен быть synchronized!
                            } catch(Exception e) {
                                System.err.println("\n[ОШИБКА ФОНОВОЙ ЗАПИСИ]: " + e.getMessage());
                            }
                        }).start();

                        System.out.println("Запущена фоновая загрузка, можете пока работать с текущими данными...");
                    }
                    case "7" -> {
                        Product productToDelete = readSafe("Введите id товара для удаления: ", scanner, id -> {
                            return warehouse.findProductById(id)
                                    .orElseThrow(() -> new IllegalArgumentException("Товара с ID [" + id + "] нет на складе!"));
                        });
                        warehouse.removeProduct(productToDelete.getId(), productToDelete.getCategory());
                        System.out.println("Товар '" + productToDelete.getName() + "' успешно удален!");
                }
                    case "8" -> {
                        Product productToSell = readSafe("Введите id товара для продажи: ", scanner, id -> {
                            return warehouse.findProductById(id)
                                    .orElseThrow(() -> new IllegalArgumentException("Товара с ID [\" + id + \"] нет на складе!"));
                        });
                        int count = readSafe("Введите количество единиц товара для продажи: ", scanner, c -> {
                            int qty = Integer.parseInt(c);
                           if (productToSell.getQuantity() < qty) throw new IllegalArgumentException("Введенное количество превышает имеющееся на складе!");
                           return qty;
                        });
                        warehouse.sellProduct(productToSell.getId(), productToSell.getCategory(), count);
                    }
                    case "0" -> {
                        System.out.println("Выход из програмы...");
                        isRunning = false;
                    }
                    default -> System.out.println("Ошибка! Введите 0, 1 или 2");
                }
            } catch (ExitToMenuException e) {
                System.out.println("Возврат в главное меню...");
            }

        }
    }
}
