package io.github.error0327.rokidsettings;

/** Choices are saved by name so changing their menu order preserves existing assignments. */
enum ButtonAction {
    ORIGINAL("Original"), CLICK("Click"), BACK("Android Back"), SELECT("Select focused"),
    UP("Up one step"), DOWN("Down one step"), DISABLED("Disabled");

    final String label;
    private static final ButtonAction[] CHOICES = values();
    // The low four bits of a live pointer reply carry RingMotion flags.
    static final int RIGHT = 4, LEFT = 8, CENTER = 12;
    static final int CUSTOM_CENTER = 1 << 16;

    ButtonAction(String label) { this.label = label; }

    ButtonAction next() {
        return CHOICES[(ordinal() + 1) % CHOICES.length];
    }

    static int pack(ButtonAction right, ButtonAction left) {
        return (right.ordinal() << RIGHT) | (left.ordinal() << LEFT);
    }

    static ButtonAction read(int flags, int shift) {
        return CHOICES[(flags >>> shift) & 15];
    }
}
