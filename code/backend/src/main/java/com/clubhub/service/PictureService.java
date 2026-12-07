package com.clubhub.service;

import com.clubhub.entities.Picture;
import com.clubhub.entities.PictureOwner;
import com.clubhub.repository.PictureRepository;

import java.io.IOException;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Saving, removing and linking to profile photos and club icons. Templates call it as ${@pictures.studentUrl(id)} and
 * ${@pictures.clubUrl(id)}, which give the picture's URL or null, so a page shows the letters when there's no picture.
 */
@Service("pictures")
public class PictureService {

    /** Big enough for a phone photo, small enough to keep the database light. */
    public static final long MAX_BYTES = 2 * 1024 * 1024;

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/png", "PNG",
            "image/jpeg", "JPG",
            "image/gif", "GIF",
            "image/webp", "WebP");

    private final PictureRepository pictureRepository;

    public PictureService(PictureRepository pictureRepository) {
        this.pictureRepository = pictureRepository;
    }

    /**
     * The URL of a student's profile photo, or null if they haven't uploaded one.
     *
     * @param studentId the student's database ID
     * @return the URL, or null
     */
    @Transactional(readOnly = true)
    public String studentUrl(Long studentId) {
        return url(PictureOwner.STUDENT, studentId);
    }

    /**
     * The URL of a club's icon, or null if its officers haven't uploaded one.
     *
     * @param clubId the club's ID
     * @return the URL, or null
     */
    @Transactional(readOnly = true)
    public String clubUrl(Long clubId) {
        return url(PictureOwner.CLUB, clubId);
    }

    /**
     * Checks an upload and saves it, replacing any picture the owner already had.
     *
     * @param owner   student or club
     * @param ownerId the student's or club's ID
     * @param file    the uploaded file
     * @return null when it was saved, otherwise the message to show
     */
    @Transactional
    public String save(PictureOwner owner, Long ownerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return "Choose a picture to upload.";
        }
        if (file.getSize() > MAX_BYTES) {
            return "That picture is too big. Pictures can be up to 2 MB.";
        }
        String type = file.getContentType();
        if (type == null || !ALLOWED_TYPES.containsKey(type)) {
            return "Pictures must be PNG, JPG, GIF or WebP.";
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException unreadable) {
            return "That picture couldn't be read. Please try again.";
        }
        if (!looksLikeImage(data)) {
            return "Pictures must be PNG, JPG, GIF or WebP.";
        }
        Picture picture = pictureRepository.findByOwnerAndOwnerId(owner, ownerId)
                .orElseGet(() -> new Picture(owner, ownerId));
        picture.replace(type, data);
        pictureRepository.save(picture);
        return null;
    }

    /**
     * Removes a picture, so the letters show again.
     *
     * @param owner   student or club
     * @param ownerId the student's or club's ID
     */
    @Transactional
    public void remove(PictureOwner owner, Long ownerId) {
        pictureRepository.deleteByOwnerAndOwnerId(owner, ownerId);
    }

    private String url(PictureOwner owner, Long ownerId) {
        if (ownerId == null) {
            return null;
        }
        String path = owner == PictureOwner.STUDENT ? "/pictures/students/" : "/pictures/clubs/";
        return pictureRepository.findUpdatedAt(owner, ownerId)
                .map(updated -> path + ownerId + "?v=" + updated.toEpochMilli())
                .orElse(null);
    }

    /**
     * Checks the file's first bytes, since the browser's content type is only what the file name claims.
     *
     * @param data the uploaded bytes
     * @return true for a PNG, JPG, GIF or WebP file
     */
    private static boolean looksLikeImage(byte[] data) {
        if (data.length < 12) {
            return false;
        }
        boolean png = (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G';
        boolean jpg = (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8;
        boolean gif = data[0] == 'G' && data[1] == 'I' && data[2] == 'F';
        boolean webp = data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
        return png || jpg || gif || webp;
    }
}
