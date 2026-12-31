package dnd.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * A window for the players' screen that shows one handout: a picture (a map, a letter, a portrait) or a few lines of text.
 * Drag it to the playtable monitor and press F11. Esc closes it.
 */
public final class HandoutWindow {
    private HandoutWindow() { }

    public static void showImage(Window owner, String title, Image image) {
        ImageView view = new ImageView(image);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        StackPane root = new StackPane(view);
        root.setStyle("-fx-background-color: black;");
        view.fitWidthProperty().bind(root.widthProperty());
        view.fitHeightProperty().bind(root.heightProperty());
        open(owner, title, root, Math.min(1000, Math.max(400, image.getWidth())), Math.min(750, Math.max(300, image.getHeight())));
    }

    public static void showText(Window owner, String title, String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setFont(Font.font("Georgia", FontWeight.NORMAL, 30));
        label.setStyle("-fx-text-fill: #f3ead3;");
        label.setMaxWidth(900);
        StackPane root = new StackPane(label);
        root.setPadding(new Insets(40));
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: #1c1710;");
        open(owner, title, root, 900, 600);
    }

    private static void open(Window owner, String title, StackPane root, double w, double h) {
        Stage stage = new Stage();
        stage.setTitle(title == null || title.isBlank() ? "Handout" : title);
        if (owner != null) stage.initOwner(owner);
        Scene scene = new Scene(root, w, h);
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) stage.close();
            else if (e.getCode() == KeyCode.F11) stage.setFullScreen(!stage.isFullScreen());
        });
        stage.setScene(scene);
        stage.setFullScreenExitHint("F11 or Esc to leave");
        stage.show();
    }
}
