package org.example.client.model;

import org.example.shared.Message;

public interface NetworkListener {
    void onMessageReceived(Message msg);
}