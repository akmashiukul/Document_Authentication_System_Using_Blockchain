package com.example.demo;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label loginStatusLabel;
    @FXML private Button loginBtn;

    @FXML
    private void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText().trim();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Please enter username and password.");
            return;
        }

        loginBtn.setDisable(true);
        loginStatusLabel.setVisible(false);

        new Thread(() -> {
            try {
                UserService userService = new UserService();
                UserModel user = userService.login(username, password);

                javafx.application.Platform.runLater(() -> {
                    loginBtn.setDisable(false);
                    if (user == null) {
                        showError("✘ Invalid username or password.");
                    } else {
                        loadMainScreen(user);
                    }
                });

            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> {
                    loginBtn.setDisable(false);
                    showError("✘ Error: " + e.getMessage());
                });
            }
        }).start();
    }

    private void loadMainScreen(UserModel user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("hello-view.fxml"));
            Scene scene = new Scene(loader.load());

            HelloController controller = loader.getController();
            controller.initUser(user);

            Stage stage = (Stage) loginBtn.getScene().getWindow();
            stage.setScene(scene);
            stage.show();

        } catch (Exception e) {
            showError("✘ Failed to load screen: " + e.getMessage());
        }
    }

    private void showError(String message) {
        loginStatusLabel.setText(message);
        loginStatusLabel.setVisible(true);
    }
}