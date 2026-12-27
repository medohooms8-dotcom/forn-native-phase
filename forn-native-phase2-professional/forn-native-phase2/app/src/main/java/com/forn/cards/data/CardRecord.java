package com.forn.cards.data;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "cards", indices = {@Index(value = {"cardNumber"}, unique = true)})
public class CardRecord {
    @PrimaryKey(autoGenerate = true) public long id;
    public String cardNumber;
    public String ownerName;
    public String phone;
    public int members;
    public int dailyQuota;
    public String notes;
    public long createdAt;

    public CardRecord(String cardNumber, String ownerName, String phone, int members, int dailyQuota, String notes, long createdAt) {
        this.cardNumber = cardNumber;
        this.ownerName = ownerName;
        this.phone = phone;
        this.members = members;
        this.dailyQuota = dailyQuota;
        this.notes = notes;
        this.createdAt = createdAt;
    }
}
