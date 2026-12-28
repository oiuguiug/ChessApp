package com.example.chessapp;

public final class NativeBridge {
    static {
        System.loadLibrary("nativeeval");
    }
    private NativeBridge() {}
    public static native int evalBoard(String fen);
}
