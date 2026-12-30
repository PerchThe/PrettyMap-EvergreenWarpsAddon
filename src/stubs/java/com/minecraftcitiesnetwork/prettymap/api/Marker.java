package com.minecraftcitiesnetwork.prettymap.api;

public final class Marker {
    public static Builder point(double x, double y, double z) {
        throw new UnsupportedOperationException("Compile-only stub");
    }

    public static String plain(String text) {
        throw new UnsupportedOperationException("Compile-only stub");
    }

    public static final class Builder {
        public Builder label(String label) { return this; }
        public Builder detail(String detail) { return this; }
        public Builder icon(String icon) { return this; }
        public Builder colour(int colour) { return this; }
        public Builder fill(int fill, double opacity) { return this; }
        public Builder width(double width) { return this; }
        public Builder size(double size) { return this; }
        public Builder importance(int importance) { return this; }
        public Builder distance(double nearest, double farthest) { return this; }
        public Marker build() { throw new UnsupportedOperationException("Compile-only stub"); }
    }
}
