package app;

public record Preferences(int charWidth, int charHeight, int width) {

    public static Preferences DEFAULT = new Preferences(7, 14, 1440);

    public static Preferences fromString(String line) {
        String[] params = line.split("-");
        int charWidth = Integer.parseInt(params[0]);
        int charHeight = Integer.parseInt(params[1]);
        int width = Integer.parseInt(params[2]);

        return new Preferences(charWidth, charHeight, width);
    }
}