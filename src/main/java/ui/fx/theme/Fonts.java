package ui.fx.theme;

import javafx.scene.text.Font;

/** Loads the bundled Inter font. If anything fails the CSS falls back to the system font. */
public final class Fonts {

    private Fonts() { }

    public static void load() {
        String[] files = {"Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold"};
        for (String f : files) {
            try (java.io.InputStream in = Fonts.class.getResourceAsStream("/fonts/" + f + ".otf")) {
                if (in != null) Font.loadFont(in, 14);
            } catch (Exception ignored) {
                // font is optional
            }
        }
        if (Boolean.getBoolean("musicwave.debug")) {
            for (String fam : Font.getFamilies()) {
                if (fam.startsWith("Inter")) System.out.println("Font family: " + fam);
            }
        }
    }
}
