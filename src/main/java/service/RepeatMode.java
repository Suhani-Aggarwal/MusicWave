package service;

/** What happens when a song ends by itself. Pressing Next always moves on, in every mode. */
public enum RepeatMode {
    OFF("Repeat off"), ALL("Repeat all"), ONE("Repeat one");

    private final String label;

    RepeatMode(String label) { this.label = label; }

    public String label() { return label; }

    /** OFF -> ALL -> ONE -> OFF */
    public RepeatMode next() {
        RepeatMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** Safe parse for saved data; unknown text means OFF. */
    public static RepeatMode parse(String text) {
        if (text != null) {
            for (RepeatMode m : values()) {
                if (m.name().equalsIgnoreCase(text.trim())) return m;
            }
        }
        return OFF;
    }
}
