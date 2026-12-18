package com.salesmanager.shop.model.catalog.stock;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** What a stock import did (ADR 0022). */
public class ReadableStockImportResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private String countedAt;
    private int received;
    private int updated;
    private List<String> olderThanLastCount = new ArrayList<>();
    private List<String> notFound = new ArrayList<>();
    private List<String> noStockRow = new ArrayList<>();
    private List<String> invalid = new ArrayList<>();

    public String getCountedAt() {
        return countedAt;
    }

    public void setCountedAt(String countedAt) {
        this.countedAt = countedAt;
    }

    public int getReceived() {
        return received;
    }

    public void setReceived(int received) {
        this.received = received;
    }

    public int getUpdated() {
        return updated;
    }

    public void setUpdated(int updated) {
        this.updated = updated;
    }

    public List<String> getOlderThanLastCount() {
        return olderThanLastCount;
    }

    public void setOlderThanLastCount(List<String> olderThanLastCount) {
        this.olderThanLastCount = olderThanLastCount;
    }

    public List<String> getNotFound() {
        return notFound;
    }

    public void setNotFound(List<String> notFound) {
        this.notFound = notFound;
    }

    public List<String> getNoStockRow() {
        return noStockRow;
    }

    public void setNoStockRow(List<String> noStockRow) {
        this.noStockRow = noStockRow;
    }

    public List<String> getInvalid() {
        return invalid;
    }

    public void setInvalid(List<String> invalid) {
        this.invalid = invalid;
    }
}
