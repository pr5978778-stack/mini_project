package server;

import java.io.*;
import java.net.Socket;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import model.Recipe;
import model.User;
import net.Request;
import net.Response;

public class ClientHandler extends Thread {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());

            Request req;
            while ((req = (Request) in.readObject()) != null) {
                System.out.println("Action: " + req.getAction());
                handleRequest(req);
            }
        } catch (EOFException eof) {
            // client closed
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    private void handleRequest(Request req) {
        try {
            switch (req.getAction()) {
                case "REGISTER":
                    handleRegister((User) req.getPayload());
                    break;
                case "LOGIN":
                    handleLogin((User) req.getPayload());
                    break;
                case "ADD_RECIPE":
                    handleAddRecipe((Recipe) req.getPayload());
                    break;
                case "GET_ALL":
                    handleGetAll();
                    break;
                case "SEARCH":
                    handleSearch((String) req.getPayload());
                    break;
                case "RATE":
                    // payload is int[]{recipeId, stars}
                    int[] arr = (int[]) req.getPayload();
                    handleRate(arr[0], arr[1]);
                    break;
                default:
                    sendResponse(new Response(false, "Unknown action", null));
            }
        } catch (Exception e) {
            e.printStackTrace();
            try { sendResponse(new Response(false, "Server error: " + e.getMessage(), null)); } catch (IOException ignored) {}
        }
    }

    private void handleRegister(User user) throws SQLException, ClassNotFoundException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            String check = "SELECT id FROM users WHERE username=?";
            PreparedStatement ps = con.prepareStatement(check);
            ps.setString(1, user.getUsername());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                sendResponse(new Response(false, "Username already exists", null));
                return;
            }
            String insert = "INSERT INTO users (username, password) VALUES (?, ?)";
            PreparedStatement ps2 = con.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS);
            ps2.setString(1, user.getUsername());
            ps2.setString(2, user.getPassword());
            ps2.executeUpdate();
            ResultSet keys = ps2.getGeneratedKeys();
            if (keys.next()) {
                user.setId(keys.getInt(1));
            }
            sendResponse(new Response(true, "Registered successfully", user));
        }
    }

    private void handleLogin(User user) throws SQLException, ClassNotFoundException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            String q = "SELECT id, username FROM users WHERE username=? AND password=?";
            PreparedStatement ps = con.prepareStatement(q);
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPassword());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                User u = new User();
                u.setId(rs.getInt("id"));
                // username already set
                u = new User(rs.getString("username"), null);
                u.setId(rs.getInt("id"));
                sendResponse(new Response(true, "Login ok", u));
            } else {
                sendResponse(new Response(false, "Invalid credentials", null));
            }
        }
    }

    private void handleAddRecipe(Recipe r) throws SQLException, ClassNotFoundException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            String insert = "INSERT INTO recipes (title, category, ingredients, steps, user_id) VALUES (?,?,?,?,?)";
            PreparedStatement ps = con.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, r.getTitle());
            ps.setString(2, r.getCategory());
            ps.setString(3, r.getIngredients());
            ps.setString(4, r.getSteps());
            ps.setInt(5, r.getUserId());
            ps.executeUpdate();
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) r.setId(keys.getInt(1));
            sendResponse(new Response(true, "Recipe added", r));
        }
    }

    private void handleGetAll() throws SQLException, ClassNotFoundException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            String q = "SELECT * FROM recipes ORDER BY id DESC";
            Statement st = con.createStatement();
            ResultSet rs = st.executeQuery(q);
            List<Recipe> list = new ArrayList<>();
            while (rs.next()) {
                Recipe r = new Recipe();
                r.setId(rs.getInt("id"));
                r = mapRecipeFromResultSet(rs);
                list.add(r);
            }
            sendResponse(new Response(true, "OK", list));
        }
    }

    private void handleSearch(String term) throws SQLException, ClassNotFoundException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            String q = "SELECT * FROM recipes WHERE title LIKE ? OR category LIKE ? ORDER BY id DESC";
            PreparedStatement ps = con.prepareStatement(q);
            String pattern = "%" + term + "%";
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ResultSet rs = ps.executeQuery();
            List<Recipe> list = new ArrayList<>();
            while (rs.next()) {
                Recipe r = mapRecipeFromResultSet(rs);
                list.add(r);
            }
            sendResponse(new Response(true, "OK", list));
        }
    }

    private Recipe mapRecipeFromResultSet(ResultSet rs) throws SQLException {
        Recipe r = new Recipe();
        r.setId(rs.getInt("id"));
        // title/category/ingredients/steps are private final in constructor; use reflection via setters? we used constructor earlier.
        // set via direct methods:
        try {
            java.lang.reflect.Field f;
            f = r.getClass().getDeclaredField("title"); f.setAccessible(true); f.set(r, rs.getString("title"));
            f = r.getClass().getDeclaredField("category"); f.setAccessible(true); f.set(r, rs.getString("category"));
            f = r.getClass().getDeclaredField("ingredients"); f.setAccessible(true); f.set(r, rs.getString("ingredients"));
            f = r.getClass().getDeclaredField("steps"); f.setAccessible(true); f.set(r, rs.getString("steps"));
            f = r.getClass().getDeclaredField("rating"); f.setAccessible(true); f.set(r, rs.getDouble("rating"));
            f = r.getClass().getDeclaredField("ratingCount"); f.setAccessible(true); f.set(r, rs.getInt("rating_count"));
            f = r.getClass().getDeclaredField("userId"); f.setAccessible(true); f.set(r, rs.getInt("user_id"));
        } catch (Exception ex) {
            throw new SQLException("Reflection error mapping recipe: " + ex.getMessage());
        }
        return r;
    }

    private void handleRate(int recipeId, int stars) throws SQLException, ClassNotFoundException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            // fetch current
            String q = "SELECT rating, rating_count FROM recipes WHERE id=?";
            PreparedStatement ps = con.prepareStatement(q);
            ps.setInt(1, recipeId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                sendResponse(new Response(false, "Recipe not found", null));
                return;
            }
            double rating = rs.getDouble("rating");
            int count = rs.getInt("rating_count");
            double newRating = ((rating * count) + stars) / (count + 1);
            String u = "UPDATE recipes SET rating=?, rating_count=? WHERE id=?";
            PreparedStatement ps2 = con.prepareStatement(u);
            ps2.setDouble(1, newRating);
            ps2.setInt(2, count + 1);
            ps2.setInt(3, recipeId);
            ps2.executeUpdate();
            sendResponse(new Response(true, "Rated successfully", null));
        }
    }

    private void sendResponse(Response resp) throws IOException {
        out.writeObject(resp);
        out.flush();
    }
}
