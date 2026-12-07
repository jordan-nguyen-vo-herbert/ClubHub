package com.clubhub.repository;

import com.clubhub.entities.Picture;
import com.clubhub.entities.PictureOwner;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Uploaded pictures, looked up by what they belong to.
 */
public interface PictureRepository extends JpaRepository<Picture, Long> {

    Optional<Picture> findByOwnerAndOwnerId(PictureOwner owner, Long ownerId);

    /**
     * Only the time a picture changed, so pages can build its URL without loading the image itself.
     *
     * @param owner   student or club
     * @param ownerId the student's or club's ID
     * @return when the picture last changed, or nothing if there isn't one
     */
    @Query("SELECT p.updatedAt FROM Picture p WHERE p.owner = :owner AND p.ownerId = :ownerId")
    Optional<Instant> findUpdatedAt(@Param("owner") PictureOwner owner, @Param("ownerId") Long ownerId);

    void deleteByOwnerAndOwnerId(PictureOwner owner, Long ownerId);
}
