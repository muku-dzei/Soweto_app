package com.example.sowetomarketplace.data.model;

public class ChatMessage {
    public static final int ROLE_USER = 0;
    public static final int ROLE_AI   = 1;

    public final int role;
    public final String text;
    public final boolean streaming; // true while AI is "typing"
    public final long timestamp;

    public ChatMessage(int role, String text) {
        this(role, text, false);
    }

    public ChatMessage(int role, String text, boolean streaming) {
        this.role = role;
        this.text = text;
        this.streaming = streaming;
        this.timestamp = System.currentTimeMillis();
    }
}