package com.forn.cards.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "operations")
public class BreadOperation {
    @PrimaryKey(autoGenerate = true) public long id;
    public long cardId;
    public String cardNumber;
    public String ownerName;
    public int quantity;
    public long timestamp;
    public String note;

    public BreadOperation(long cardId, String cardNumber, String ownerName, int quantity, long timestamp, String note) {
        this.cardId = cardId;
        this.cardNumber = cardNumber;
        this.ownerName = ownerName;
        this.quantity = quantity;
        this.timestamp = timestamp;
        this.note = note;
    }
}
