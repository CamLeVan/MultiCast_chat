package com.fragmented.download.multicast_chat;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class LoginController {

    @FXML
    private TextField usernameField;
    @FXML
    private TextField addressField;
    @FXML
    private TextField portField;

    @FXML
    void joinChat(ActionEvent event) {
        String username = usernameField.getText();
        String address = addressField.getText();
        String portStr = portField.getText();

        if (username.isEmpty() || address.isEmpty() || portStr.isEmpty()) {
            showAlert("Input Error", "All fields are required.");
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portStr);
            if (port < 1024 || port > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            showAlert("Input Error", "Port must be a number between 1024 and 65535.");
            return;
        }

        try {
            // Load the chat window
            FXMLLoader loader = new FXMLLoader(getClass().getResource("chat.fxml"));
            Stage chatStage = new Stage();
            chatStage.setScene(new Scene(loader.load()));

            // Get the chat controller and pass the user data
            HelloController chatController = loader.getController();
            chatController.initData(username, address, port);
            
            // Load CSS
            final URL css = HelloApplication.class.getResource("styles.css");
            if (css != null) {
                chatStage.getScene().getStylesheets().add(css.toExternalForm());
            }

            chatStage.setTitle("Multicast Chat - " + username);
            chatStage.show();

            // Close the login window
            ((Stage) ((Node) event.getSource()).getScene().getWindow()).close();

        } catch (IOException e) {
            e.printStackTrace();
            showAlert("Error", "Could not open chat window.");
        }
    }

    private void showAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
