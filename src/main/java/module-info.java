module com.fragmented.download.multicast_chat {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;
    requires org.kordamp.bootstrapfx.core;

    opens com.fragmented.download.multicast_chat to javafx.fxml;
    exports com.fragmented.download.multicast_chat;
}