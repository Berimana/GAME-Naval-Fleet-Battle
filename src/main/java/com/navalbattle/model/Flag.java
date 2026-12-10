package com.navalbattle.model;

/**
 * Country flags a commander can sail under.
 * <p>
 * The model only stores <i>data</i> (a layout and RGB colours). Drawing them is the
 * job of the view ({@code com.navalbattle.view.FlagIcon}). This keeps the model free of
 * any Swing/AWT dependency, which is the whole point of MVC.
 */
public enum Flag {
    FRANCE("France", Layout.VERTICAL_STRIPES, 0x0055A4, 0xFFFFFF, 0xEF4135),
    ITALY("Italy", Layout.VERTICAL_STRIPES, 0x009246, 0xFFFFFF, 0xCE2B37),
    IRELAND("Ireland", Layout.VERTICAL_STRIPES, 0x169B62, 0xFFFFFF, 0xFF883E),
    BELGIUM("Belgium", Layout.VERTICAL_STRIPES, 0x000000, 0xFDDA24, 0xEF3340),
    GERMANY("Germany", Layout.HORIZONTAL_STRIPES, 0x000000, 0xDD0000, 0xFFCE00),
    NETHERLANDS("Netherlands", Layout.HORIZONTAL_STRIPES, 0xAE1C28, 0xFFFFFF, 0x21468B),
    AUSTRIA("Austria", Layout.HORIZONTAL_STRIPES, 0xC8102E, 0xFFFFFF, 0xC8102E),
    UKRAINE("Ukraine", Layout.HORIZONTAL_STRIPES, 0x0057B7, 0xFFD700),
    POLAND("Poland", Layout.HORIZONTAL_STRIPES, 0xFFFFFF, 0xDC143C),
    JAPAN("Japan", Layout.DISC, 0xFFFFFF, 0xBC002D),
    BANGLADESH("Bangladesh", Layout.DISC, 0x006A4E, 0xF42A41),
    SWEDEN("Sweden", Layout.NORDIC_CROSS, 0x006AA7, 0xFECC00),
    DENMARK("Denmark", Layout.NORDIC_CROSS, 0xC8102E, 0xFFFFFF),
    FINLAND("Finland", Layout.NORDIC_CROSS, 0xFFFFFF, 0x003580),
    SWITZERLAND("Switzerland", Layout.CENTERED_CROSS, 0xDA291C, 0xFFFFFF);

    /** How the colours are arranged. */
    public enum Layout { VERTICAL_STRIPES, HORIZONTAL_STRIPES, DISC, NORDIC_CROSS, CENTERED_CROSS }

    private final String countryName;
    private final Layout layout;
    private final int[] colors;

    // LEARNING NOTE: "int... colors" is a varargs parameter - any number of ints.
    Flag(String countryName, Layout layout, int... colors) {
        this.countryName = countryName;
        this.layout = layout;
        this.colors = colors;
    }

    public String countryName() { return countryName; }
    public Layout layout() { return layout; }

    /** Defensive copy so nobody can modify the enum's internal array. */
    public int[] colors() { return colors.clone(); }

    @Override
    public String toString() { return countryName; }
}
