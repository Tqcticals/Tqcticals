package com.example.harvesterhoe;

public class BatchData {
    public int wheat = 0, carrots = 0, potatoes = 0, beetroots = 0;
    public double essence = 0, money = 0;

    public boolean hasData() {
        return wheat > 0 || carrots > 0 || potatoes > 0 || beetroots > 0 || essence > 0 || money > 0;
    }

    public void reset() {
        wheat = carrots = potatoes = beetroots = 0;
        essence = money = 0;
    }
}
