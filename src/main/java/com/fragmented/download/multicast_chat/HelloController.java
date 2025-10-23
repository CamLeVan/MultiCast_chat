package com.fragmented.download.multicast_chat;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.util.Callback;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.UnknownHostException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class HelloController {

    // FXML Fields
    @FXML private ListView<ChatMessage> chatListView;
    @FXML private TextField messageField;
    @FXML private ListView<String> userListView; // For user list

    // Networking
    private MulticastSocket socket;
    private InetAddress group;
    private int port;
    private volatile boolean running = true;

    // Chat Logic
    private String username;
    private String localIpAddress;
    private final ObservableList<ChatMessage> messages = FXCollections.observableArrayList();
    private final ObservableList<String> users = FXCollections.observableArrayList();
    private final Map<String, String> userIpMap = new HashMap<>(); // Maps username to IP
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");


    @FXML
    public void initialize() {
        // Set up the ListViews
        chatListView.setItems(messages);
        chatListView.setCellFactory(new MessageCellFactory());
        userListView.setItems(users);

        // Add action to send message on Enter key press
        messageField.setOnAction(event -> sendMessage());
    }

    public void initData(String username, String address, int port) {
        this.username = username;
        this.port = port;

        try {
            this.localIpAddress = InetAddress.getLocalHost().getHostAddress();
            this.group = InetAddress.getByName(address);
            this.socket = new MulticastSocket(port);
            this.socket.joinGroup(group);

            System.out.println(">> Log: Joined group " + address + ":" + port + " as " + username + " from " + localIpAddress);


            Thread listenerThread = new Thread(this::listenForMessages);
            listenerThread.setDaemon(true);
            listenerThread.start();

            // Announce joining
            broadcastMessage("JOIN", "");

        } catch (IOException e) {
            e.printStackTrace();
            showError("Network Error", "Failed to initialize multicast socket: " + e.getMessage());
        }
    }

    @FXML
    protected void sendMessage() {
        String text = messageField.getText();
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        broadcastMessage("MSG", text);
        messageField.clear();
    }

    private void broadcastMessage(String type, String content) {
        try {
            // Protocol: TYPE|USERNAME|IP_ADDRESS|CONTENT
            String message = String.join("|", type, this.username, this.localIpAddress, content);
            byte[] buffer = message.getBytes();
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length, group, port);
            socket.send(packet);
            System.out.println(">> Log: Sent message: " + message);
        } catch (IOException e) {
            e.printStackTrace();
            showError("Send Error", "Failed to send message: " + e.getMessage());
        }
    }

    private void listenForMessages() {
        byte[] buffer = new byte[2048];
        while (running) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                String received = new String(packet.getData(), 0, packet.getLength());
                System.out.println(">> Log: Received raw message: " + received);


                // Parse message: TYPE|USERNAME|IP_ADDRESS|CONTENT
                String[] parts = received.split("\\|", 4);
                if (parts.length < 3) {
                    System.out.println(">> Log: Ignored malformed message.");
                    continue;
                }

                String type = parts[0];
                String msgUsername = parts[1];
                String msgIp = parts[2];
                String content = (parts.length > 3) ? parts[3] : "";

                Platform.runLater(() -> {
                    String userIdentifier = msgUsername + " (" + msgIp + ")";
                    switch (type) {
                        case "JOIN":
                            if (!userIpMap.containsKey(msgUsername)) {
                                System.out.println(">> Log: User joined: " + userIdentifier);
                                userIpMap.put(msgUsername, msgIp);
                                users.add(userIdentifier);
                                messages.add(new ChatMessage("System", userIdentifier + " has joined the chat.", LocalTime.now(), false));
                                // Respond to the new user so they know who is here
                                broadcastMessage("PRESENCE", "");
                            }
                            break;
                        case "LEAVE":
                            System.out.println(">> Log: User left: " + userIdentifier);
                            userIpMap.remove(msgUsername);
                            users.remove(userIdentifier);
                            messages.add(new ChatMessage("System", userIdentifier + " has left the chat.", LocalTime.now(), false));
                            break;
                        case "MSG":
                            System.out.println(">> Log: Chat message from " + userIdentifier);
                            boolean isSelf = msgUsername.equals(this.username) && msgIp.equals(this.localIpAddress);
                            messages.add(new ChatMessage(msgUsername, content, LocalTime.now(), isSelf));
                            break;
                        case "PRESENCE":
                             if (!userIpMap.containsKey(msgUsername) && !msgUsername.equals(this.username)) {
                                System.out.println(">> Log: Detected presence of: " + userIdentifier);
                                userIpMap.put(msgUsername, msgIp);
                                users.add(userIdentifier);
                            }
                            break;
                    }
                });

            } catch (IOException e) {
                if (running) {
                    System.err.println(">> Log: Error receiving message: " + e.getMessage());
                }
            }
        }
    }

    public void shutdown() {
        System.out.println(">> Log: Shutting down. Broadcasting LEAVE message.");
        running = false;
        broadcastMessage("LEAVE", "");
        if (socket != null) {
            try {
                socket.leaveGroup(group);
            } catch (IOException e) {
                e.printStackTrace();
            }
            socket.close();
        }
    }
    
    private void showError(String title, String content) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(content);
            alert.showAndWait();
        });
    }

    // --- Data class for a message ---
    public static class ChatMessage {
        private final String sender;
        private final String text;
        private final LocalTime timestamp;
        private final boolean isFromSelf;

        public ChatMessage(String sender, String text, LocalTime timestamp, boolean isFromSelf) {
            this.sender = sender;
            this.text = text;
            this.timestamp = timestamp;
            this.isFromSelf = isFromSelf;
        }

        public String getSender() { return sender; }
        public String getText() { return text; }
        public String getFormattedTimestamp() { return timestamp.format(TIME_FORMATTER); }
        public boolean isFromSelf() { return isFromSelf; }
    }

    // --- Custom CellFactory for the ListView ---
    private static class MessageCellFactory implements Callback<ListView<ChatMessage>, ListCell<ChatMessage>> {
        @Override
        public ListCell<ChatMessage> call(ListView<ChatMessage> param) {
            return new ListCell<>() {
                private final HBox container = new HBox();
                private final VBox messageBubble = new VBox();
                private final Text senderText = new Text();
                private final Text messageText = new Text();
                private final Text timestampText = new Text();

                {
                    // Structure: HBox -> VBox (bubble) -> (sender, message, timestamp)
                    messageBubble.getChildren().addAll(senderText, messageText, timestampText);
                    container.getChildren().add(messageBubble);
                    setGraphic(container);
                    
                    // Styling classes
                    messageBubble.getStyleClass().add("message-bubble");
                    senderText.getStyleClass().add("sender");
                    messageText.getStyleClass().add("text");
                    timestampText.getStyleClass().add("timestamp");
                }

                @Override
                protected void updateItem(ChatMessage message, boolean empty) {
                    super.updateItem(message, empty);
                    if (empty || message == null) {
                        setText(null);
                        setGraphic(null);
                    } else {
                        senderText.setText(message.getSender());
                        messageText.setText(message.getText());
                        timestampText.setText(message.getFormattedTimestamp());

                        // Clear previous styles
                        messageBubble.getStyleClass().removeAll("self", "other", "system");

                        if ("System".equals(message.getSender())) {
                            container.setAlignment(Pos.CENTER);
                            messageBubble.getStyleClass().add("system");
                        } else if (message.isFromSelf()) {
                            container.setAlignment(Pos.CENTER_RIGHT);
                            messageBubble.getStyleClass().add("self");
                        } else {
                            container.setAlignment(Pos.CENTER_LEFT);
                            messageBubble.getStyleClass().add("other");
                        }
                        setGraphic(container);
                    }
                }
            };
        }
    }
}
