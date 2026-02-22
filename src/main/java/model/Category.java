package model;

public enum Category {
    FOOD("Продукты питания"),
    TECHNICS("Электроника");

    private final String description;

    Category(String description) {
        this.description = description;
    }
    public String getDescription() {
        return description;
    }
}
