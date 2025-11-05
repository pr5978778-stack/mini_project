package model;

import java.io.Serializable;

public class Recipe implements Serializable {
    private static final long serialVersionUID = 1L;
    private int id;
    private String title;
    private String category;
    private String ingredients; // newline separated
    private String steps; // newline separated
    private double rating;
    private int ratingCount;
    private int userId;

    public Recipe() {}

    public Recipe(String title, String category, String ingredients, String steps, int userId) {
        this.title = title;
        this.category = category;
        this.ingredients = ingredients;
        this.steps = steps;
        this.userId = userId;
    }

    // getters and setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getIngredients() { return ingredients; }
    public String getSteps() { return steps; }
    public double getRating() { return rating; }
    public int getRatingCount() { return ratingCount; }
    public int getUserId() { return userId; }
    public void setRating(double rating) { this.rating = rating; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
    // toString for display
    @Override
    public String toString() {
        return "Recipe{id=" + id + ", title='" + title + "', category='" + category + "', rating=" + rating + "}";
    }
}
