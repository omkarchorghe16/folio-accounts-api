package com.foliopro.accounts.admin.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One good backup of the database. The backup script writes the rows; this service only reads them. */
@Entity
@Table(name = "backup_runs")
public class BackupRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "table_count", nullable = false)
    private int tableCount;

    protected BackupRun() {
    }

    public BackupRun(Instant finishedAt, long sizeBytes, int tableCount) {
        this.finishedAt = finishedAt;
        this.sizeBytes = sizeBytes;
        this.tableCount = tableCount;
    }

    public Long getId() {
        return id;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public int getTableCount() {
        return tableCount;
    }
}
