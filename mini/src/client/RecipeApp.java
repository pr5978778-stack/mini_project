package client;

import model.Recipe;
import model.User;
import net.Request;
import net.Response;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.util.List;

public class RecipeApp extends JFrame {
    private RecipeClient client;
    private User currentUser;

    // UI components
    private CardLayout cards = new CardLayout();
    private JPanel mainPanel = new JPanel(cards);

    private DefaultListModel<Recipe> listModel = new DefaultListModel<>();
    private JList<Recipe> recipeJList = new JList<>(listModel);

    public RecipeApp() {
        setTitle("Recipe Sharing Client");
        setSize(800, 500);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        try {
            client = new RecipeClient("localhost", 6000);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot connect to server: " + e.getMessage());
            System.exit(0);
        }

        buildLoginCard();
        buildMainCard();

        add(mainPanel);
        cards.show(mainPanel, "login");
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                client.close();
            }
        });
    }

    private void buildLoginCard() {
        JPanel login = new JPanel(new GridBagLayout());
        login.setBorder(new EmptyBorder(20,20,20,20));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5,5,5,5);
        JTextField username = new JTextField(15);
        JPasswordField password = new JPasswordField(15);
        JButton btnLogin = new JButton("Login");
        JButton btnRegister = new JButton("Register");

        c.gridx=0;c.gridy=0; login.add(new JLabel("Username:"), c);
        c.gridx=1; login.add(username,c);
        c.gridx=0;c.gridy=1; login.add(new JLabel("Password:"), c);
        c.gridx=1; login.add(password,c);
        c.gridx=0;c.gridy=2; login.add(btnLogin,c);
        c.gridx=1; login.add(btnRegister,c);

        btnLogin.addActionListener(e -> {
            try {
                User u = new User(username.getText().trim(), new String(password.getPassword()));
                Response resp = client.sendRequest(new Request("LOGIN", u));
                if (resp.isSuccess()) {
                    currentUser = (User) resp.getData();
                    JOptionPane.showMessageDialog(this, "Welcome " + username.getText());
                    refreshRecipes();
                    cards.show(mainPanel, "home");
                } else {
                    JOptionPane.showMessageDialog(this, resp.getMessage());
                }
            } catch (Exception ex) { ex.printStackTrace(); JOptionPane.showMessageDialog(this, "Error: "+ex.getMessage()); }
        });

        btnRegister.addActionListener(e -> {
            try {
                User u = new User(username.getText().trim(), new String(password.getPassword()));
                Response resp = client.sendRequest(new Request("REGISTER", u));
                if (resp.isSuccess()) {
                    JOptionPane.showMessageDialog(this, "Registered. You can login now.");
                } else {
                    JOptionPane.showMessageDialog(this, resp.getMessage());
                }
            } catch (Exception ex) { ex.printStackTrace(); JOptionPane.showMessageDialog(this, "Error: "+ex.getMessage()); }
        });

        mainPanel.add(login, "login");
    }

    private void buildMainCard() {
        JPanel home = new JPanel(new BorderLayout(10,10));
        home.setBorder(new EmptyBorder(10,10,10,10));

        // top controls
        JPanel top = new JPanel();
        JButton btnRefresh = new JButton("Refresh");
        JTextField searchField = new JTextField(20);
        JButton btnSearch = new JButton("Search");
        JButton btnAdd = new JButton("Add Recipe");
        JButton btnLogout = new JButton("Logout");
        top.add(btnRefresh); top.add(new JLabel("Search:")); top.add(searchField); top.add(btnSearch); top.add(btnAdd); top.add(btnLogout);
        home.add(top, BorderLayout.NORTH);

        recipeJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(recipeJList);
        home.add(scroll, BorderLayout.CENTER);

        JPanel right = new JPanel(new GridLayout(0,1,5,5));
        JButton btnView = new JButton("View Details");
        JButton btnRate = new JButton("Rate (1-5)");
        right.add(btnView); right.add(btnRate);
        home.add(right, BorderLayout.EAST);

        // actions
        btnRefresh.addActionListener(e -> refreshRecipes());
        btnSearch.addActionListener(e -> {
            String term = searchField.getText().trim();
            if (term.isEmpty()) refreshRecipes();
            else searchRecipes(term);
        });
        btnAdd.addActionListener(e -> showAddDialog());
        btnLogout.addActionListener(e -> { currentUser = null; cards.show(mainPanel, "login"); });

        btnView.addActionListener(e -> {
            Recipe r = recipeJList.getSelectedValue();
            if (r == null) { JOptionPane.showMessageDialog(this, "Select a recipe first"); return; }
            showRecipeDetails(r);
        });

        btnRate.addActionListener(e -> {
            Recipe r = recipeJList.getSelectedValue();
            if (r == null) { JOptionPane.showMessageDialog(this, "Select a recipe first"); return; }
            String s = JOptionPane.showInputDialog(this, "Rate (1-5):");
            try {
                int stars = Integer.parseInt(s);
                if (stars < 1 || stars > 5) throw new NumberFormatException();
                int[] payload = new int[]{r.getId(), stars};
                Response resp = client.sendRequest(new Request("RATE", payload));
                JOptionPane.showMessageDialog(this, resp.getMessage());
                refreshRecipes();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Invalid rating");
            } catch (Exception ex) { ex.printStackTrace(); JOptionPane.showMessageDialog(this, "Error: "+ex.getMessage()); }
        });

        mainPanel.add(home, "home");
    }

    private void showAddDialog() {
        JTextField title = new JTextField(20);
        JTextField category = new JTextField(20);
        JTextArea ingredients = new JTextArea(5,20);
        JTextArea steps = new JTextArea(8,20);

        JPanel p = new JPanel(new GridLayout(0,1));
        p.add(new JLabel("Title:")); p.add(title);
        p.add(new JLabel("Category:")); p.add(category);
        p.add(new JLabel("Ingredients (one per line):")); p.add(new JScrollPane(ingredients));
        p.add(new JLabel("Steps (one per line):")); p.add(new JScrollPane(steps));

        int res = JOptionPane.showConfirmDialog(this, p, "Add Recipe", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            Recipe r = new Recipe(title.getText().trim(), category.getText().trim(), ingredients.getText(), steps.getText(), currentUser != null ? currentUser.getId() : 0);
            try {
                Response resp = client.sendRequest(new Request("ADD_RECIPE", r));
                JOptionPane.showMessageDialog(this, resp.getMessage());
                refreshRecipes();
            } catch (Exception ex) { ex.printStackTrace(); JOptionPane.showMessageDialog(this, "Error: "+ex.getMessage()); }
        }
    }

    private void showRecipeDetails(Recipe r) {
        String text = "Title: " + r.getTitle() + "\nCategory: " + r.getCategory() + "\n\nIngredients:\n" + r.getIngredients() + "\n\nSteps:\n" + r.getSteps() + "\n\nRating: " + r.getRating() + " (" + r.getRatingCount() + " reviews)";
        JTextArea ta = new JTextArea(text);
        ta.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(ta), "Recipe Details", JOptionPane.INFORMATION_MESSAGE);
    }

    private void refreshRecipes() {
        try {
            Response resp = client.sendRequest(new Request("GET_ALL", null));
            if (resp.isSuccess()) {
                List<Recipe> list = (List<Recipe>) resp.getData();
                listModel.clear();
                for (Recipe r : list) listModel.addElement(r);
            } else {
                JOptionPane.showMessageDialog(this, resp.getMessage());
            }
        } catch (Exception e) { e.printStackTrace(); JOptionPane.showMessageDialog(this, "Error: "+e.getMessage()); }
    }

    private void searchRecipes(String term) {
        try {
            Response resp = client.sendRequest(new Request("SEARCH", term));
            if (resp.isSuccess()) {
                List<Recipe> list = (List<Recipe>) resp.getData();
                listModel.clear();
                for (Recipe r : list) listModel.addElement(r);
            } else {
                JOptionPane.showMessageDialog(this, resp.getMessage());
            }
        } catch (Exception e) { e.printStackTrace(); JOptionPane.showMessageDialog(this, "Error: "+e.getMessage()); }
    }
}
