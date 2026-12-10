package com.navalbattle.model;

public enum GameMode {
    VS_COMPUTER("Player vs Computer"),
    VS_FRIEND("Player vs Friend (same screen)");

    private final String label;

    GameMode(String label) { this.label = label; }

    @Override
    public String toString() { return label; }
}
