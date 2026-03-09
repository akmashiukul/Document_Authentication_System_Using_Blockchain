package com.example.demo;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class HelloController {

    // ── Tabs ──────────────────────────────────────────────────────────────────
    @FXML private TabPane tabPane;
    @FXML private Tab     registerTab;
    @FXML private Tab     verifyTab;
    @FXML private Tab     adminTab;

    // ── Logout ────────────────────────────────────────────────────────────────
    @FXML private Button logoutBtn;

    // ── Register tab ──────────────────────────────────────────────────────────
    @FXML private Label             regFileLabel;
    @FXML private Button            registerBtn;
    @FXML private ProgressIndicator regLoader;
    @FXML private Label             regStatusLabel;

    // ── Verify tab ────────────────────────────────────────────────────────────
    @FXML private Label             verFileLabel;
    @FXML private Button            verifyBtn;
    @FXML private ProgressIndicator verLoader;
    @FXML private Label             verStatusLabel;

    // ── Admin tab ─────────────────────────────────────────────────────────────
    @FXML private PasswordField privateKeyField;
    @FXML private CheckBox      showKeyCheckbox;
    @FXML private Label         adminStatusLabel;

    // ── State ─────────────────────────────────────────────────────────────────
    private File             selectedRegisterFile;
    private File             selectedVerifyFile;
    private UserModel        currentUser;
    private BlockchainService blockchainService; // set via Admin tab

    // ─────────────────────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        // Buttons stay disabled until a private key is applied via Admin tab
        registerBtn.setDisable(true);
        verifyBtn.setDisable(true);
    }

    /**
     * Called right after FXML is loaded to pass the logged-in user.
     * - Admin:   sees all 3 tabs (Register, Verify, Admin)
     * - Regular: sees only Verify tab; must still apply key first
     */
    public void initUser(UserModel user) {
        this.currentUser = user;

        if (!user.isAdmin()) {
            // Remove Register and Admin tabs — regular users don't need them
            tabPane.getTabs().remove(registerTab);
            tabPane.getTabs().remove(adminTab);

            // ✅ Auto-initialise blockchain service for regular users
            // They have no Admin tab to set the key, so we connect automatically
            try {
                blockchainService = new BlockchainService(
                        "0xaf67f70c6d83e1663f2e1a0ab874a30291868e5305f55fe4f2d8a19f5a0c3f6f"
                );
                verifyBtn.setDisable(false); // ✅ Unlock verify immediately
            } catch (Exception e) {
                verStatusLabel.setText("✘ Blockchain connection failed: " + e.getMessage());
                verStatusLabel.setVisible(true);
            }

        }
        // Admin stays disabled until they apply a key in the Admin tab
    }

    // ── Logout ────────────────────────────────────────────────────────────────

    @FXML
    private void handleLogout() {
        try {
            if (blockchainService != null) {
                blockchainService.shutdown();
                blockchainService = null;
            }
            Parent loginRoot = FXMLLoader.load(
                    getClass().getResource("/com/example/demo/login.fxml")
            );
            Stage stage = (Stage) logoutBtn.getScene().getWindow();
            stage.setScene(new Scene(loginRoot));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── Admin — apply private key ─────────────────────────────────────────────

    @FXML
    private void handleApplyPrivateKey() {
        String key = privateKeyField.getText().trim();

        if (key.isEmpty()) {
            showAdminStatus("⚠ Please enter a private key.", "status-warn");
            return;
        }

        try {
            if (blockchainService != null) blockchainService.shutdown();
            blockchainService = new BlockchainService(key);

            showAdminStatus("✔ Key applied. Wallet: " + blockchainService.getAddress(), "status-ok");

            // Unlock Register (admin only — already removed for regular users)
            if (tabPane.getTabs().contains(registerTab)) {
                registerBtn.setDisable(false);
            }
            verifyBtn.setDisable(false);

        } catch (Exception e) {
            showAdminStatus("✘ Invalid key: " + e.getMessage(), "status-error");
            registerBtn.setDisable(true);
            verifyBtn.setDisable(true);
        }
    }

    // ── Admin — toggle key visibility ─────────────────────────────────────────

    @FXML
    private void handleToggleKeyVisibility() {
        // JavaFX PasswordField has no built-in show; we manipulate font to hint visibility.
        // For a real show/hide, swap PasswordField <-> TextField programmatically:
        if (showKeyCheckbox.isSelected()) {
            privateKeyField.setStyle("-fx-font-family: monospace; -fx-text-fill: #aaaaaa;");
        } else {
            privateKeyField.setStyle("");
        }
    }

    private void showAdminStatus(String msg, String styleClass) {
        adminStatusLabel.setText(msg);
        adminStatusLabel.getStyleClass().removeAll("status-ok", "status-warn", "status-error");
        adminStatusLabel.getStyleClass().add(styleClass);
        adminStatusLabel.setVisible(true);
    }

    // ── Register — select file ────────────────────────────────────────────────

    @FXML
    private void handleRegisterSelectFile(ActionEvent event) {
        selectedRegisterFile = chooseFile(event);
        if (selectedRegisterFile != null) {
            regFileLabel.setText(selectedRegisterFile.getName());
            // Only enable if a key has been applied
            registerBtn.setDisable(blockchainService == null);
            regStatusLabel.setVisible(false);
        }
    }

    // ── Register — action ─────────────────────────────────────────────────────

    @FXML
    private void handleRegisterAction() {
        if (selectedRegisterFile == null || blockchainService == null) return;

        regLoader.setVisible(true);
        registerBtn.setDisable(true);
        regStatusLabel.setVisible(true);
        regStatusLabel.setStyle("-fx-text-fill: #E65100;");
        regStatusLabel.setText("Hashing file and contacting blockchain...");

        new Thread(() -> {
            String[] txHash = {null};
            Exception[] error = {null};

            try {
                String fileHash = hashFile(selectedRegisterFile);
                System.out.println("SHA-256 Hash: " + fileHash);
                txHash[0] = blockchainService.storeHash(fileHash); // ✅ use shared instance
                System.out.println("TX Hash: " + txHash[0]);
            } catch (Exception e) {
                error[0] = e;
            }

            Platform.runLater(() -> {
                regLoader.setVisible(false);
                registerBtn.setDisable(false);

                if (error[0] == null) {
                    regStatusLabel.setStyle(
                            "-fx-text-fill: #2ecc71; -fx-font-size: 15px; -fx-font-weight: bold;");
                    regStatusLabel.setText("✔ Registered! TX: " + txHash[0].substring(0, 16) + "...");
                } else {
                    regStatusLabel.setStyle(
                            "-fx-text-fill: #e74c3c; -fx-font-size: 15px; -fx-font-weight: bold;");
                    regStatusLabel.setText("✘ Error: " + error[0].getMessage());
                }
            });
        }).start();
    }

    // ── Verify — select file ──────────────────────────────────────────────────

    @FXML
    private void handleVerifySelectFile(ActionEvent event) {
        selectedVerifyFile = chooseFile(event);
        if (selectedVerifyFile != null) {
            verFileLabel.setText(selectedVerifyFile.getName());
            verifyBtn.setDisable(blockchainService == null);
            verStatusLabel.setVisible(false);
        }
    }

    // ── Verify — action ───────────────────────────────────────────────────────

    @FXML
    private void handleVerifyAction() {
        if (selectedVerifyFile == null || blockchainService == null) return;

        verLoader.setVisible(true);
        verifyBtn.setDisable(true);
        verStatusLabel.setVisible(true);
        verStatusLabel.setStyle("-fx-text-fill: #E65100;");
        verStatusLabel.setText("Querying blockchain...");

        new Thread(() -> {
            String[] result = {null};
            Exception[] error = {null};

            try {
                String fileHash = hashFile(selectedVerifyFile);
                System.out.println("File SHA-256: " + fileHash);
                boolean found = blockchainService.verifyHash(fileHash); // ✅ use shared instance
                result[0] = found ? "MATCH" : "NO_MATCH";
            } catch (Exception e) {
                error[0] = e;
            }

            Platform.runLater(() -> {
                verLoader.setVisible(false);
                verifyBtn.setDisable(false);

                if (error[0] != null) {
                    verStatusLabel.setStyle(
                            "-fx-text-fill: #e74c3c; -fx-font-size: 15px; -fx-font-weight: bold;");
                    verStatusLabel.setText("✘ Error: " + error[0].getMessage());
                } else if ("MATCH".equals(result[0])) {
                    verStatusLabel.setStyle(
                            "-fx-text-fill: #2ecc71; -fx-font-size: 15px; -fx-font-weight: bold;");
                    verStatusLabel.setText("✔ Authentic: Matches blockchain record!");
                } else {
                    verStatusLabel.setStyle(
                            "-fx-text-fill: #e74c3c; -fx-font-size: 15px; -fx-font-weight: bold;");
                    verStatusLabel.setText("✘ Not Found: No matching record on blockchain.");
                }
            });
        }).start();
    }

    // ── Hashing helpers ───────────────────────────────────────────────────────

    private String hashFile(File file) throws Exception {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".png")  || name.endsWith(".jpg") ||
                name.endsWith(".jpeg") || name.endsWith(".bmp") ||
                name.endsWith(".gif")  || name.endsWith(".pdf")) {
            return hashBytes(file);
        } else {
            return hashSHA256(readFile(file));
        }
    }

    private String hashBytes(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1)
                digest.update(buffer, 0, bytesRead);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : digest.digest())
            sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private String hashSHA256(String content) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = digest.digest(content.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : hashBytes)
            hex.append(String.format("%02x", b));
        return hex.toString();
    }

    private String readFile(File file) throws IOException {
        StringBuilder content = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null)
                content.append(line).append("\n");
        }
        return content.toString();
    }

    // ── File chooser ──────────────────────────────────────────────────────────

    private File chooseFile(ActionEvent event) {
        FileChooser fc = new FileChooser();

        // Set the initial directory (default path)
        File initialDirectory = new File("C:\\Users\\Ashikul\\Documents\\Coding\\testing_project_documents");
        if (initialDirectory.exists() && initialDirectory.isDirectory()) {
            fc.setInitialDirectory(initialDirectory);
        }

        // Configure BEFORE showing dialog
        fc.setTitle("Select a document");
        fc.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Text, Image & PDF Files",
                        "*.txt", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp", "*.pdf"
                )
        );

        // Get the window BEFORE showing dialog
        Window stage = ((Button) event.getSource()).getScene().getWindow();

        // Show dialog only once
        return fc.showOpenDialog(stage);
    }
}