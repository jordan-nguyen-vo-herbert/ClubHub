package com.clubhub.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * An uploaded picture: a student's profile photo or a club's icon. Kept in its own table instead of on Student and
 * Club, so loading a student or a club never pulls the image bytes along with it.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"owner_type", "owner_id"}))
public class Picture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false)
    private PictureOwner owner;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(nullable = false)
    private String contentType;

    /** bytea on PostgreSQL and a binary column on H2, sized for the 2 MB upload limit. */
    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "image_data", nullable = false, length = 2 * 1024 * 1024)
    private byte[] data;

    /** When the picture last changed, added to its URL so browsers show a new picture straight away. */
    @Column(nullable = false)
    private Instant updatedAt;

    protected Picture() {
    }

    public Picture(PictureOwner owner, Long ownerId) {
        this.owner = owner;
        this.ownerId = ownerId;
    }

    public Long getId() {
        return id;
    }

    public PictureOwner getOwner() {
        return owner;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Swaps in a new image.
     *
     * @param contentType the image type, e.g. image/png
     * @param data        the image bytes
     */
    public void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
        this.updatedAt = Instant.now();
    }
}
