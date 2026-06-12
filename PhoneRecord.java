package org.example;

import java.time.LocalDateTime;

public class PhoneRecord {
    private String phone;
    private String fileName;
    private String senderUsername;
    private String senderFirstName;
    private LocalDateTime timestamp;

    public PhoneRecord(String phone, String fileName, String senderUsername, String senderFirstName) {
        this.phone = phone;
        this.fileName = fileName;
        this.senderUsername = senderUsername;
        this.senderFirstName = senderFirstName;
        this.timestamp = LocalDateTime.now();
    }

    // getters
    public String getPhone() { return phone; }
    public String getFileName() { return fileName; }
    public String getSenderUsername() { return senderUsername; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("📞 %s | %s | %s | %s",
                phone, fileName, senderUsername, timestamp.toLocalDate());
    }
}